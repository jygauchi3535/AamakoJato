#!/usr/bin/env python3
"""Software-only loopback; creates no GPIO/motor connection."""
import hashlib, hmac, socket, subprocess, time, unittest, urllib.request, urllib.error
from pathlib import Path

GATEWAY=Path(__file__).resolve().parents[1]/"gateway"/"BenchGateway.java"
DEVICE="jato-test"
class Gateway(unittest.TestCase):
    def test_loopback(self):
        with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as probe:
            probe.bind(("127.0.0.1",0));port=probe.getsockname()[1]
        proc=subprocess.Popen(["java","--add-modules","jdk.httpserver",str(GATEWAY),"--device",DEVICE,"--port",str(port)],
                              stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
        self.addCleanup(self.stop,proc)
        key=None
        while True:
            line=proc.stdout.readline()
            if not line: self.fail("Gateway failed to start (port 18004 must be free)")
            if line.startswith("BENCH KEY "):key=bytes.fromhex(line.split(": ")[1].strip())
            if line.startswith("LOCAL COMMANDS:"):break
        self.assertIsNotNone(key)
        s=socket.socket(socket.AF_INET,socket.SOCK_DGRAM);self.addCleanup(s.close);s.settimeout(.3)
        target=("127.0.0.1",port)
        def udp(raw,answer=True):
            s.sendto(raw.encode("ascii"),target)
            if not answer:
                with self.assertRaises(socket.timeout):s.recvfrom(1024)
                return
            return s.recvfrom(1024)[0].decode("ascii")
        def sign(raw):return raw+" "+hmac.new(key,raw.encode("ascii"),hashlib.sha256).hexdigest()
        def status():
            with urllib.request.urlopen("http://127.0.0.1:18004/bench",timeout=2) as res:
                return dict(line.split("=",1) for line in res.read().decode().splitlines())
        def command(action,headers=True):
            data=f"device={DEVICE}\naction={action}\n".encode()
            req=urllib.request.Request("http://127.0.0.1:18004/bench/command",data=data,headers={"X-AJ-Bench":"1","Content-Type":"application/x-aj-cps-bench"} if headers else {})
            try:
                with urllib.request.urlopen(req,timeout=2) as res:return res.status
            except urllib.error.HTTPError as e:return e.code
        boot="1"*32;nonce="2"*32
        offer=udp(f"AJ4 DISCOVER {DEVICE} {nonce}").split()
        registered=udp(f"AJ4 REGISTER {DEVICE} {boot} {nonce} {offer[4]}").split()
        session=registered[6]
        seq=0
        def poll(arm,out,ack,valid=True):
            nonlocal seq
            seq+=1;raw=f"AJ6 POLL {DEVICE} {boot} {session} {seq} {arm} {out} {ack}"
            response=udp(sign(raw) if valid else raw+" "+"0"*64,valid)
            if not valid:return
            pre,tag=response.rsplit(" ",1);self.assertEqual(sign(pre),response)
            parts=pre.split();self.assertEqual(parts[:6],["AJ6","CMD",DEVICE,boot,session,str(seq)])
            return int(parts[7]),parts[8]
        def check(ok,label):
            self.assertTrue(ok,label);print("[PASS]",label,flush=True)
        check(status()["auth"]=="UNAVAILABLE","Registration alone cannot authorize actuation")
        check(command("ON")==409,"ON rejected before authentication")
        check(command("ON",False)==405,"Browser-style POST without protocol header rejected")
        check(poll("-", "OFF",0)==(0,"OFF"),"Initial authenticated OFF reconciliation")
        check(command("ON")==409,"Unarmed ON rejected")
        arm="3"*32
        poll(arm,"OFF",0,False)
        check(status()["armed"]=="NO","Forged HMAC does not arm or update status")
        check(poll(arm,"OFF",0)==(0,"OFF") and status()["armed"]=="YES","Signed arm report accepted")
        check(command("ON")==200,"One locally armed ON accepted")
        check(status()["requested"]=="ON" and status()["acknowledged"]=="OFF","Request distinguished from applied output")
        check(command("ON")==409,"Repeated ON rejected")
        ident,action=poll(arm,"OFF",0)
        check((ident,action)==(1,"ON"),"ON command delivered")
        check(poll(arm,"ON",1)==(1,"ON") and status()["acknowledged"]=="ON","Authenticated ACK confirms GPIO report")
        raw=f"AJ6 POLL {DEVICE} {boot} {session} {seq} {arm} ON 1"
        udp(sign(raw),False)
        check(command("OFF")==200,"OFF requested")
        ident,action=poll(arm,"ON",1)
        check((ident,action)==(2,"OFF"),"OFF delivered on next poll")
        check(poll("-","OFF",2)==(2,"OFF") and status()["acknowledged"]=="OFF","OFF reconciled")
        poll(arm,"OFF",2)
        check(command("ON")==409,"Consumed arm token cannot be reused")
        arm="4"*32;poll(arm,"OFF",2)
        check(command("ON")==200,"New arm permits distinct test")
        self.assertEqual(poll(arm,"OFF",2),(3,"ON"))
        start=time.monotonic()
        while time.monotonic()-start<60.5:
            cmd,action=poll(arm,"ON",3)
            if action=="OFF":break
            time.sleep(.4)
        check(action=="OFF" and cmd==4,"Continuous authenticated polls do not renew 60-second ON lease")
        poll("-","OFF",4)
        arm="5"*32;poll(arm,"OFF",4)
        check(command("ON")==200,"Third arm enables timeout exercise")
        self.assertEqual(poll(arm,"OFF",4),(5,"ON"));poll(arm,"ON",5)
        time.sleep(3.2)
        snap=status()
        check(snap["auth"]=="UNAVAILABLE" and snap["acknowledged"]=="UNKNOWN" and snap["requested"]=="OFF","Lost authenticated poll expires ON and invalidates observation")
        check(command("ON")==409,"No automatic restart or stale ON")
        self.assertEqual(poll("-","OFF",5),(6,"OFF"))
        poll("-","OFF",6)
        check(status()["acknowledged"]=="OFF" and status()["armed"]=="NO","Reconnect requires new arm")
    @staticmethod
    def stop(proc):
        if proc.poll() is None:
            proc.stdin.write("QUIT\n");proc.stdin.flush()
            try:proc.wait(timeout=3)
            except subprocess.TimeoutExpired:proc.kill();proc.wait()
        proc.stdin.close();proc.stdout.close()
if __name__=="__main__":unittest.main(verbosity=2)
