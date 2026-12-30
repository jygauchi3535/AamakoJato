#!/usr/bin/env python3
"""Quiet local USB console for the isolated relay bench; never logs the key."""
import argparse
import getpass
import re
import subprocess
import sys
import time

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--port",default="COM3")
    p.add_argument("--clipboard",action="store_true",help="Read the private gateway key from Windows clipboard, without echo")
    a=p.parse_args()
    try:
        import serial
    except ImportError:
        raise SystemExit("Run with PlatformIO's Python (pyserial is installed there).")
    if a.clipboard:
        if sys.platform!="win32":raise SystemExit("--clipboard is only supported on Windows")
        key=subprocess.check_output(["powershell.exe","-NoProfile","-Command","Get-Clipboard -Raw"],text=True).strip()
    else:
        key=getpass.getpass("Enter private BENCH KEY: ").strip()
    if not re.fullmatch(r"[0-9a-fA-F]{64}",key):
        raise SystemExit("Invalid key length or format. Copy the key alone, not its label.")
    ser=serial.Serial()
    ser.port=a.port;ser.baudrate=115200;ser.timeout=.2;ser.dtr=False;ser.rts=False
    def collect(seconds):
        end=time.monotonic()+seconds
        while time.monotonic()<end:
            line=ser.readline().decode(errors="replace").strip()
            if line and not line.startswith("CPS_HEARTBEAT_ACK"):
                print(line,flush=True)
    try:
        ser.open()
        time.sleep(3);ser.reset_input_buffer()
        ser.write(("BENCHKEY "+key+"\n").encode("ascii"));ser.flush();del key
        collect(15)
        print("Local isolated relay bench only. Enter STATUS; no motor/load power connected.")
        while True:
            command=input("Arduino > ").strip().upper()
            if command=="EXIT":break
            if command not in {"STATUS","ARM","OFF","FORGET"}:
                print("Commands: STATUS | ARM | OFF | FORGET | EXIT");continue
            ser.reset_input_buffer();ser.write((command+"\n").encode("ascii"));ser.flush();collect(2)
    except (KeyboardInterrupt,EOFError):
        print("\nClosing console; requesting local OFF.")
    finally:
        if ser.is_open:
            try:ser.write(b"OFF\n");ser.flush();collect(.5)
            except (serial.SerialException,OSError):pass
            ser.close()
    return 0
if __name__=="__main__":sys.exit(main())
