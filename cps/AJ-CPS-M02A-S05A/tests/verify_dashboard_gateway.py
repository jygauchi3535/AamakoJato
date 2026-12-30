#!/usr/bin/env python3
"""S05A UDP + localhost read-only HTTP software regression."""
from pathlib import Path
import queue, re, socket, subprocess, threading, time
from http.client import HTTPConnection

ROOT=Path(__file__).resolve().parents[1]
ID="jato-test"
BOOT="1"*32
BOOT2="2"*32
NONCE="a"*32
HEX=re.compile(r"[0-9a-f]{32}\Z")
count=0

def check(condition,label):
    global count
    if not condition: raise AssertionError(label)
    count+=1; print("[PASS]",label,flush=True)

class Gateway:
    def __enter__(self):
        with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as s:
            s.bind(("127.0.0.1",0)); self.port=s.getsockname()[1]
        self.lines=queue.Queue()
        self.proc=subprocess.Popen(["java","--add-modules","jdk.httpserver",str(ROOT/"gateway"/"PresenceGateway.java"),"--device",ID,
            "--port",str(self.port)],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,
            text=True,bufsize=1)
        def read():
            for line in self.proc.stdout: self.lines.put(line.strip())
        threading.Thread(target=read,daemon=True).start()
        self.sock=socket.socket(socket.AF_INET,socket.SOCK_DGRAM); self.sock.bind(("127.0.0.1",0))
        self.sock.settimeout(.3)
        self.wait_line("READY",20)
        return self
    def wait_line(self,prefix,timeout=5):
        end=time.monotonic()+timeout
        while time.monotonic()<end:
            try: line=self.lines.get(timeout=max(.01,end-time.monotonic()))
            except queue.Empty: break
            if line.startswith(prefix): return line
            if line.startswith("ERROR"): raise RuntimeError(line)
        raise AssertionError("Missing gateway line "+prefix)
    def request(self,msg):
        self.sock.sendto(msg.encode("ascii"),("127.0.0.1",self.port))
        try: return self.sock.recvfrom(1024)[0].decode("ascii").split(" ")
        except socket.timeout:return None
    def status(self):
        self.proc.stdin.write("STATUS\n"); self.proc.stdin.flush()
        # State announcements may also be queued. Take the most recent line.
        line=self.wait_line("STATUS")
        while True:
            try:
                more=self.lines.get(timeout=.1)
                if more.startswith("STATUS"): line=more
            except queue.Empty:return line
    def __exit__(self,*args):
        self.sock.close()
        try:
            self.proc.stdin.write("QUIT\n");self.proc.stdin.flush();self.proc.wait(timeout=5)
        finally:
            if self.proc.poll() is None:self.proc.kill();self.proc.wait()
            self.proc.stdin.close();self.proc.stdout.close()

def offer(g):
    r=g.request(f"AJ4 DISCOVER {ID} {NONCE}")
    check(r is not None and r[:4]==["AJ4","OFFER",ID,NONCE] and len(r)==5 and HEX.fullmatch(r[4]),"Valid discovery offer with echoed nonce")
    return r[4]

def register(g,instance,boot=BOOT):
    return g.request(f"AJ4 REGISTER {ID} {boot} {NONCE} {instance}")

def hb(g,session,seq,boot=BOOT):
    return g.request(f"AJ4 HEARTBEAT {ID} {boot} {session} {seq}")

def http(method="GET",path="/status"):
    c=HTTPConnection("127.0.0.1",18004,timeout=2)
    try:
        c.request(method,path)
        res=c.getresponse();return res.status,res.read().decode("ascii"),res.getheader("Cache-Control")
    finally:c.close()

def snapshot(state,seq=None):
    status,body,cache=http()
    check(status==200 and cache=="no-store" and "schema=AJ-CPS-PRESENCE-1\n" in body
          and f"presence={state}\n" in body and "actuation=DISABLED\nmeasured=UNAVAILABLE\n" in body
          and (seq is None or f"sequence={seq}\n" in body),"HTTP snapshot "+state)

def main():
    with Gateway() as g:
        check("presence=UNKNOWN" in g.status(),"Initial presence unknown")
        snapshot("UNKNOWN",0)
        check(http("POST")[0]==405,"HTTP POST rejected")
        check(http(path="/status/on")[0]==404,"HTTP command path rejected")
        check(http(path="/status?on=true")[0]==404,"HTTP query command rejected")
        check(g.request("AJ4 DISCOVER wrong "+NONCE) is None,"Unknown ID ignored")
        check(g.request(f"AJ4 DISCOVER {ID} invalid") is None,"Invalid discovery nonce ignored")
        check(g.request(f"AJ4 DISCOVER {ID} {NONCE} extra") is None,"Extra data rejected")
        check(g.request("X"*257) is None,"Oversized datagram rejected")
        check(g.request(f"AJ4 ON {ID} {NONCE}") is None,"No actuation command")
        inst=offer(g)
        check("presence=UNKNOWN" in g.status(),"Discovery alone does not register device")
        check(register(g,"f"*32) is None,"Wrong gateway instance rejected")
        r=register(g,inst)
        check(r is not None and len(r)==8 and r[:6]==["AJ4","REGISTERED",ID,BOOT,NONCE,inst] and HEX.fullmatch(r[6]) and r[7]=="0","Registration returns new session with sequence zero")
        session=r[6]
        check("presence=ONLINE" in g.status(),"Registration online")
        check(register(g,inst)==r,"Duplicate registration idempotent")
        check(register(g,inst,BOOT2) is None,"Different boot cannot replace fresh session")
        check(hb(g,"f"*32,1) is None,"Unknown session rejected")
        check(hb(g,session,1,BOOT2) is None,"Wrong boot rejected")
        check(hb(g,session,0) is None,"Zero sequence rejected")
        check(hb(g,session,4294967296) is None,"Sequence overflow rejected")
        check(hb(g,session,"01") is None,"Noncanonical sequence rejected")
        check(hb(g,session,1)==["AJ4","ACK",ID,BOOT,session,"1"],"Heartbeat ACK")
        check(hb(g,session,2)==["AJ4","ACK",ID,BOOT,session,"2"],"Increasing sequence accepted")
        snapshot("ONLINE",2)
        check(hb(g,session,1) is None,"Lower sequence replay rejected")
        check(register(g,inst)[7]=="2","Re-registration reports previous sequence")
        # Demonstrate duplicate heartbeats and registrations do not prolong liveness.
        start=time.monotonic()
        time.sleep(2.3)
        check(hb(g,session,2)==["AJ4","ACK",ID,BOOT,session,"2"],"Duplicate ACK can be repeated")
        time.sleep(2)
        check(register(g,inst)[6]==session,"Repeated register retains session before expiry")
        time.sleep(max(0,6.4-(time.monotonic()-start)))
        check("presence=OFFLINE" in g.status(),"Presence expires despite duplicate traffic")
        snapshot("OFFLINE",2)
        check(hb(g,session,3) is None,"Expired token cannot revive session")
        new=register(g,inst,BOOT2)
        check(new is not None and new[6]!=session and new[7]=="0","New boot obtains distinct session after expiry")
        check(hb(g,session,3) is None,"Old session still rejected")
        check(hb(g,new[6],1,BOOT2)[-1]=="1","Reconnected heartbeat acknowledged")
        check("actuation=DISABLED" in g.status(),"Status is presence only")
    check(g.proc.returncode==0,"Graceful gateway shutdown")
    try:
        http();raise AssertionError("HTTP server still reachable")
    except OSError:check(True,"Status endpoint stops with gateway")
    with Gateway() as h:
        snapshot("UNKNOWN",0)
        newinst=offer(h)
        check(newinst!=inst,"Gateway restart changes instance")
        check(register(h,inst) is None,"Old instance registration rejected after restart")
        check(hb(h,new[6],2,BOOT2) is None,"Old heartbeat rejected after restart")
        r=register(h,newinst,BOOT2)
        check(r is not None and r[6]!=new[6],"Fresh registration after gateway restart")
    check(h.proc.returncode==0,"Second graceful shutdown")
    # Verify default LAN-safety gate without touching a LAN.
    p=subprocess.run(["java","--add-modules","jdk.httpserver",str(ROOT/"gateway"/"PresenceGateway.java"),"--device",ID,"--bind","192.168.1.10"],
        input="",text=True,capture_output=True,timeout=20)
    check(p.returncode!=0 and "allow-lan" in p.stderr,"LAN bind requires explicit opt-in")
    print(f"RESULT: {count}/{count} PASS; UDP and local HTTP software emulation only")

if __name__=="__main__":main()
