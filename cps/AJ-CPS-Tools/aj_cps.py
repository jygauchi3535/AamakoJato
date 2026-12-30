#!/usr/bin/env python3
"""Aamako Jato CPS development tools. No flash-writing commands."""
import argparse
import datetime as dt
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import stat
import subprocess
import sys
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[2]
FLASH_BYTES = 4 * 1024 * 1024
NAMES = ("original.bin", "verification.bin")
MILESTONE = re.compile(r"AJ-CPS-M[0-9]{2}[A-Z0-9-]*\Z")
MAC_RX = re.compile(r"\b([0-9a-f]{2}(?::[0-9a-f]{2}){5})\b", re.I)

def require(ok, msg):
    if not ok:
        raise ValueError(msg)

def sha(p):
    h = hashlib.sha256()
    with Path(p).open("rb") as f:
        for block in iter(lambda: f.read(1024*1024), b""):
            h.update(block)
    return h.hexdigest()

def stamp():
    return dt.datetime.now().strftime("%Y%m%d-%H%M%S-%f")

def write_json(path, obj):
    Path(path).write_text(json.dumps(obj, indent=2)+"\n", encoding="utf-8")

def private_root(repo):
    # Sibling to v2.0, never inside the Git checkout under default layout.
    p = (repo.parent / "backups" / "cps").resolve()
    require(not p.is_relative_to(repo.resolve()), "Backup destination must be outside repository")
    p.mkdir(parents=True,exist_ok=True)
    return p

def run_logged(argv, log, cwd=None):
    print("Running:", subprocess.list2cmdline([str(a) for a in argv]), flush=True)
    parts = []
    with Path(log).open("a", encoding="utf-8") as f:
        with subprocess.Popen([str(a) for a in argv], cwd=cwd, stdout=subprocess.PIPE,
                              stderr=subprocess.STDOUT, text=True, errors="replace", bufsize=1) as p:
            for line in p.stdout:
                print(line, end="", flush=True)
                f.write(line)
                f.flush()
                parts.append(line)
            if p.wait() != 0:
                raise RuntimeError(f"Command failed ({p.returncode}); see {log}")
    return "".join(parts)

def tools(ns):
    base = Path.home() / ".platformio"
    py = Path(ns.esptool_python) if ns.esptool_python else base / "penv" / "Scripts" / "python.exe"
    esp = Path(ns.esptool) if ns.esptool else base / "packages" / "tool-esptoolpy" / "esptool.py"
    require(py.is_file(), f"Cannot locate PlatformIO Python: {py}")
    require(esp.is_file(), f"Cannot locate esptool.py: {esp}")
    require(re.fullmatch(r"COM[1-9][0-9]*", ns.port, re.I) is not None, "Use Windows COM port")
    return [py, esp, "--port", ns.port, "--baud", str(ns.baud), "--after", "no_reset"]

def parse_probe(out):
    chip = re.search(r"^Chip is (ESP8266EX)\s*$",out,re.M)
    mac = re.search(r"^MAC:\s*([0-9a-f:]+)\s*$",out,re.I|re.M)
    size = re.search(r"^Detected flash size:\s*4\s*MB\s*$",out,re.I|re.M)
    require(chip and mac and MAC_RX.fullmatch(mac.group(1)) and size,
            "Unexpected chip, MAC or flash capacity. Only confirmed ESP8266EX 4 MB supported.")
    return {"chip":chip.group(1),"mac":mac.group(1).lower(),"flash_bytes":FLASH_BYTES}

def expected(ns, ident):
    require(bool(MAC_RX.fullmatch(ns.expected_mac)), "Invalid expected MAC")
    require(ident["mac"] == ns.expected_mac.lower(), "MAC mismatch: refusing backup of another board")

def probe(ns):
    require(ns.confirm_load_disconnected,"Disconnect all controlled loads and confirm --confirm-load-disconnected")
    repo=Path(ns.repo_root).resolve()
    d=private_root(repo)/("probe-"+stamp())
    d.mkdir()
    observed=parse_probe(run_logged(tools(ns)+["flash_id"],d/"probe.log"))
    write_json(d/"device.json",observed)
    print("PROBE:",json.dumps(observed))
    print("Device left in bootloader/stub; reset manually only with loads disconnected.")

def verify_dir(directory, mac=None):
    d=Path(directory).resolve(strict=True)
    m=json.loads((d/"manifest.json").read_text(encoding="utf-8"))
    require(m.get("state")=="VERIFIED" and m.get("chip")=="ESP8266EX" and
            m.get("flash_bytes")==FLASH_BYTES,"Missing/invalid complete backup manifest")
    require(isinstance(m.get("mac"),str) and bool(MAC_RX.fullmatch(m["mac"])),"Invalid MAC in manifest")
    if mac: require(m["mac"]==mac.lower(),"Backup identity does not match expected MAC")
    hashes=[]
    for name in NAMES:
        p=d/name
        require(p.is_file() and not p.is_symlink() and p.stat().st_size==FLASH_BYTES,
                f"Missing or incorrect size: {name}")
        hashes.append(sha(p))
    require(hashes[0]==hashes[1]==m.get("sha256"),"Backup mismatch or corruption")
    return m

def backup(ns):
    require(ns.confirm_load_disconnected,"Disconnect all controlled loads and confirm --confirm-load-disconnected")
    repo=Path(ns.repo_root).resolve()
    d=private_root(repo)/("firmware-"+stamp())
    d.mkdir()
    print("Private backup directory:",d,flush=True)
    cmd=tools(ns)
    try:
        ident=parse_probe(run_logged(cmd+["flash_id"],d/"probe.log"))
        expected(ns,ident)
        # Both reads performed without restarting the old application between reads.
        for i,name in enumerate(NAMES,1):
            print(f"Reading full flash ({i}/2)...",flush=True)
            p=d/name
            run_logged(cmd+["read_flash","0x0","0x400000",str(p)],d/("read-"+str(i)+".log"))
            require(p.is_file() and p.stat().st_size==FLASH_BYTES,f"Incorrect length: {name}")
        a,b=(sha(d/name) for name in NAMES)
        require(a==b,"The two independent full-flash reads do not match. No verified manifest created.")
        m={"state":"VERIFIED",**ident,"sha256":a,"files":list(NAMES),
           "created_at":dt.datetime.now().astimezone().isoformat(),"port":ns.port}
        write_json(d/"manifest.json",m)
        verify_dir(d,ns.expected_mac)
        print(f"BACKUP VERIFIED: 2 x {FLASH_BYTES} bytes; SHA256={a}")
        print("BACKUP_DIR:",d)
    except Exception as ex:
        (d/"INCOMPLETE.txt").write_text(str(ex)+"\n",encoding="utf-8")
        raise
    finally:
        print("The procedure uses no-reset; keep the motor isolated. Manually reset only if returning to the original application.")
        print("Do not commit or share private backup binaries, logs or credentials.")

def build(ns):
    repo=Path(ns.repo_root).resolve()
    require(bool(MILESTONE.fullmatch(ns.milestone)),"Invalid milestone name")
    p=(repo/"cps"/ns.milestone/"firmware").resolve()
    require(p.is_relative_to(repo) and (p/"platformio.ini").is_file(),"Missing firmware project")
    pio=Path(ns.pio) if ns.pio else Path.home()/".platformio"/"penv"/"Scripts"/"pio.exe"
    require(pio.is_file(),"PlatformIO executable not found")
    log=private_root(repo)/("build-"+ns.milestone+"-"+stamp()+".log")
    run_logged([pio,"run","-e","nodemcuv2"],log,cwd=p)
    binfile=p/".pio"/"build"/"nodemcuv2"/"firmware.bin"
    require(binfile.is_file(),"Successful command but firmware.bin missing")
    print("BUILD VERIFIED:",binfile.stat().st_size,"bytes SHA256",sha(binfile))
    print("BUILD_LOG:",log)
    print("No hardware was written.")

def safe_extract(zpath,stage,target):
    seen=set()
    total=0
    with zipfile.ZipFile(zpath) as z:
        infos=z.infolist()
        require(len(infos)<=5000,"Archive contains too many entries")
        for i in infos:
            name=i.filename
            q=PurePosixPath(name)
            # Windows path safety: reject traversal, alternate streams, reserved DOS names and links.
            require(not q.is_absolute() and "\\" not in name and not any(x in (".","..") for x in name.split("/")),
                    "Unsafe archive path")
            require(q.parts and q.parts[0]==target,"Unexpected archive root")
            for part in q.parts:
                require(not re.search(r'[<>:"|?*\x00-\x1f]',part) and not part.endswith((".", " ")),
                        "Unsafe Windows path component")
                require(part.split(".")[0].upper() not in {"CON","PRN","AUX","NUL",*[f"COM{k}" for k in range(1,10)],*[f"LPT{k}" for k in range(1,10)]},
                        "Reserved Windows path component")
                require(part.casefold() not in (".git",".pio","__pycache__"),"Disallowed archive content")
            require(not stat.S_ISLNK(i.external_attr>>16),"Symbolic link in archive")
            key="/".join(q.parts).casefold()
            require(key not in seen,"Duplicate archive path")
            seen.add(key)
            total+=i.file_size
            require(total<=200*1024*1024,"Archive exceeds expanded size limit")
            dest=stage.joinpath(*q.parts)
            if i.is_dir(): dest.mkdir(parents=True,exist_ok=True)
            else:
                dest.parent.mkdir(parents=True,exist_ok=True)
                with z.open(i) as src, dest.open("xb") as out: shutil.copyfileobj(src,out)
    require((stage/target).is_dir(),"No target directory in ZIP")

def install(ns):
    repo=Path(ns.repo_root).resolve()
    target=ns.milestone
    require(bool(MILESTONE.fullmatch(target)),"Invalid milestone name")
    zpath=Path(ns.zip).resolve(strict=True)
    require(zpath.is_file() and zpath.suffix.lower()==".zip","Expected ZIP file")
    require(re.fullmatch(r"[0-9a-fA-F]{64}",ns.sha256) and sha(zpath)==ns.sha256.lower(),"ZIP SHA256 mismatch")
    cps=(repo/"cps").resolve()
    require(cps.is_dir() and cps.is_relative_to(repo),"Missing or redirected CPS directory")
    dest=cps/target
    require(not dest.is_symlink(),"Refusing symlink target")
    require(not dest.exists() or ns.replace,"Target exists; deliberate --replace required to back up old version")
    # Prepare on same filesystem, outside checkout; old target untouched until archive is validated.
    base=private_root(repo)
    stage=Path(tempfile.mkdtemp(prefix="update-stage-",dir=base))
    previous=None
    try:
        safe_extract(zpath,stage,target)
        if dest.exists():
            previous=base/(target+"-before-"+stamp())
            dest.rename(previous)
        try:
            (stage/target).rename(dest)
        except BaseException:
            if previous is not None and not dest.exists(): previous.rename(dest)
            raise
        print("INSTALLED:",dest)
        if previous is not None: print("PREVIOUS VERSION PRESERVED:",previous)
        print("No build, upload, Git staging or Git push performed.")
    finally:
        shutil.rmtree(stage,ignore_errors=True)

def main(argv=None):
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--repo-root",default=str(ROOT))
    sub=p.add_subparsers(dest="action",required=True)
    for name,fn in (("probe",probe),("backup",backup)):
        s=sub.add_parser(name)
        s.add_argument("--port",required=True)
        s.add_argument("--baud",type=int,choices=[115200,230400,460800],default=460800)
        s.add_argument("--esptool-python")
        s.add_argument("--esptool")
        s.add_argument("--confirm-load-disconnected",action="store_true")
        if name=="backup": s.add_argument("--expected-mac",required=True)
        s.set_defaults(fn=fn)
    s=sub.add_parser("verify-backup");s.add_argument("--directory",required=True);s.add_argument("--expected-mac")
    s.set_defaults(fn=lambda a: print("BACKUP VERIFIED:",json.dumps(verify_dir(a.directory,a.expected_mac))))
    s=sub.add_parser("build");s.add_argument("--milestone",default="AJ-CPS-M02A");s.add_argument("--pio")
    s.set_defaults(fn=build)
    s=sub.add_parser("install-update");s.add_argument("--milestone",required=True);s.add_argument("--zip",required=True)
    s.add_argument("--sha256",required=True);s.add_argument("--replace",action="store_true");s.set_defaults(fn=install)
    ns=p.parse_args(argv)
    try: ns.fn(ns)
    except (ValueError,OSError,RuntimeError,KeyError,zipfile.BadZipFile) as ex:
        print("ERROR:",ex,file=sys.stderr);return 1
    return 0
if __name__=="__main__": sys.exit(main())
