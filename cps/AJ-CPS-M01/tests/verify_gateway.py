"""Run from package root (Python 3.10+, Java 21+ with source launcher). No hardware."""
import json
import pathlib
import re
import subprocess
import time
from urllib.request import Request, urlopen
from urllib.error import HTTPError

ROOT = pathlib.Path(__file__).resolve().parents[1]
DEVICE = "jato-esp8266-01"
checks = 0

def check(name, cond):
    global checks
    if not cond:
        raise AssertionError(name)
    checks += 1
    print(f"[PASS] {name}", flush=True)

def main():
    p = subprocess.Popen(
        ["java", "--add-modules", "jdk.httpserver", str(ROOT / "src/LedGateway.java"), "--port", "0"],
        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, bufsize=1,
    )
    try:
        ready = p.stdout.readline().strip()
        check("Java gateway launched", bool(re.fullmatch(r"READY 127\.0\.0\.1:\d+ device=jato-esp8266-01 LED ONLY", ready)))
        base = "http://" + ready.split()[1]
        check("Local console available", p.stdout.readline().startswith("LOCAL COMMANDS"))
        def ctl(s):
            p.stdin.write(s + "\n")
            p.stdin.flush()
            return p.stdout.readline().strip()
        def req(obj=None, *, body=None, path="/led/sync", method="POST", ct="application/json"):
            if body is None:
                body=json.dumps(obj, separators=(",", ":")).encode()
            h=Request(base+path, data=body, method=method, headers={"Content-Type":ct})
            try:
                with urlopen(h,timeout=3) as r:
                    raw=r.read()
                    parsed=json.loads(raw)
                    if r.status==200:
                        assert raw==json.dumps(parsed,separators=(",", ":")).encode(), "Response must match ESP string parser"
                    return r.status,parsed
            except HTTPError as e:
                return e.code,json.loads(e.read())
        def clear():
            status, res=req({"device_id": DEVICE, "clear_command": True})
            assert status==200
            return res
        def ack(cmd):
            return req({"device_id": DEVICE,"applied_id":cmd["command_id"]})
        def status():
            return ctl("STATUS")
        check("Default startup reports unknown physical state", "session=UNKNOWN" in status() and "measured=UNAVAILABLE" in status())
        check("ON rejected before device handshake", ctl("ON").startswith("REJECTED"))
        check("Unknown device rejected", req({"device_id":"intruder","clear_command":True})[0]==403)
        check("Malformed and competing fields rejected", req(body=b'{"device_id":"jato-esp8266-01","clear_command":true,"applied_id":"x"}')[0]==400)
        check("Wrong HTTP method rejected", req(method="GET")[0]==405)
        check("Unexpected path rejected", req(path="/led/sync/other")[0]==404)
        check("Unexpected query rejected", req(path="/led/sync?x=1")[0]==404)
        check("Wrong media type rejected", req(ct="text/plain")[0]==415)
        check("Oversized body rejected", req(body=b"x"*513)[0]==413)
        check("Unsolicited acknowledgement rejected", req({"device_id":DEVICE,"applied_id":"wrong"})[0]==409)
        off=clear()
        check("Clear handshake returns OFF", off["on"] is False)
        check("Firmware-compatible compact JSON returned", "command_id" in off)
        check("ON rejected until current OFF acknowledged", ctl("ON").startswith("REJECTED"))
        code, res=ack(off)
        check("OFF acknowledged and retained", code==200 and res==off and "currentAck=true" in status())
        check("ON command accepted only after OFF acknowledgement", ctl("ON").startswith("ACCEPTED"))
        code,on=ack(off)
        check("Firmware polling obtains ON and new command ID", code==200 and on["on"] is True and on["command_id"]!=off["command_id"])
        check("Requested ON separated from ack OFF", "requested=ON acknowledged=OFF currentAck=false" in status())
        check("Duplicate previous ACK resends same pending ON", ack(off)==(200,on))
        check("Unknown command ACK rejected", req({"device_id":DEVICE,"applied_id":"wrong"})[0]==409)
        check("Next firmware poll acknowledges ON", ack(on)==(200,on) and "requested=ON acknowledged=ON currentAck=true" in status())
        check("Repeated ON does not extend lease", ctl("ON").startswith("REJECTED"))
        check("Local OFF accepted", ctl("OFF").startswith("ACCEPTED"))
        code,off2=ack(on)
        check("OFF delivered on next poll", code==200 and off2["on"] is False and off2["command_id"]!=on["command_id"])
        check("OFF confirmed by next ACK", ack(off2)==(200,off2) and "acknowledged=OFF currentAck=true" in status())
        check("Fresh ON request before reboot", ctl("ON").startswith("ACCEPTED"))
        code,on2=ack(off2)
        check("ON pending before device reboot", code==200 and on2["on"])
        off3=clear()
        check("Reboot clear cancels ON, uses new OFF command", not off3["on"] and off3["command_id"]!=on2["command_id"])
        check("Old pre-reboot ACK cannot replay ON", ack(on2)[0]==409)
        check("New clear requires new OFF acknowledgement", ctl("ON").startswith("REJECTED"))
        ack(off3)
        check("Reconciled OFF after reboot", "currentAck=true" in status())
        check("ON enabled for timeout scenario", ctl("ON").startswith("ACCEPTED"))
        _,on3=ack(off3); ack(on3)
        time.sleep(5.3)
        check("Lost heartbeat invalidates session and reported state", "session=UNKNOWN requested=OFF acknowledged=UNKNOWN" in status())
        check("Stale ACK rejected rather than replaying ON", ack(on3)[0]==409)
        check("Reconnected device must clear and obtain OFF", clear()["on"] is False)
        off4=clear(); ack(off4)
        check("ON enabled for bounded lease scenario", ctl("ON").startswith("ACCEPTED"))
        _,cmd=ack(off4)
        start=time.monotonic()
        while time.monotonic()-start < 10.5:
            time.sleep(0.8)
            code,cmd=ack(cmd)
            assert code==200
        check("Continuous heartbeat does not extend ON lease", not cmd["on"])
        check("Lease-expired OFF can be acknowledged", ack(cmd)==(200,cmd) and "acknowledged=OFF currentAck=true" in status())
        check("Gateway requests OFF on QUIT", ctl("QUIT").startswith("EXIT: OFF requested"))
        check("Graceful process exit", p.wait(timeout=5)==0)
    finally:
        if p.poll() is None:
            p.terminate()
            try: p.wait(timeout=5)
            except subprocess.TimeoutExpired: p.kill();p.wait()
    print(f"RESULT: {checks}/{checks} PASS; software HTTP emulation only",flush=True)

if __name__=="__main__":
    main()
