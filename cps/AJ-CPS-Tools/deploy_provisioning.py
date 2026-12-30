#!/usr/bin/env python3
"""Controlled deployment gate for the exact S02/S03 non-actuating provisioning release."""
import argparse
import hashlib
import json
from pathlib import Path
import sys

import aj_cps as aj

# Hashes of the released build inputs, normalized to LF for Windows Git checkouts.
APPROVED = {
    "platformio.ini": "51f59c39875e8a38909d2dd03949b33b1fb25315b8ef3f082258060d117ac6ac",
    "src/main.cpp": "d5ab7fd6f2003a7da39df0120540061d5c21cf0379c01409c63d79e72a3c523e",
    "include/ProvisioningConfig.h": "1fcc970a7668962f8818d69468431b67dc3e1f4756eb2376c53e84b01faf5793",
}

def check_sources(project):
    project=Path(project).resolve()
    for rel,expected in APPROVED.items():
        p=project/rel
        aj.require(p.is_file() and not p.is_symlink() and p.resolve().is_relative_to(project),
                   f"Missing or redirected released input: {rel}")
        actual=hashlib.sha256(p.read_bytes().replace(b"\r\n",b"\n")).hexdigest()
        aj.require(actual==expected,f"Released input changed: {rel}; do not use this deployment gate")
    for sub in ("src","include","lib","boards"):
        p=project/sub
        aj.require(not p.is_symlink(),f"Redirected build directory: {sub}")
        if p.exists():
            for f in p.rglob("*"):
                aj.require(not f.is_symlink(),f"Redirected input: {f}")
                if f.is_file():
                    aj.require(f.relative_to(project).as_posix() in APPROVED,
                               f"Unexpected build input: {f.relative_to(project)}")
    return dict(APPROVED)

def parameters(argv):
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--repo-root",default=str(aj.ROOT))
    p.add_argument("--backup-dir",required=True)
    p.add_argument("--expected-mac",required=True)
    p.add_argument("--port",required=True)
    p.add_argument("--baud",type=int,choices=[115200,230400,460800],default=115200)
    p.add_argument("--esptool-python")
    p.add_argument("--esptool")
    p.add_argument("--pio")
    p.add_argument("--confirm-load-disconnected",action="store_true")
    p.add_argument("--confirm-nodemcuv2-target",action="store_true")
    p.add_argument("--upload",action="store_true",help="Actually write flash. Without this flag, validate local files only.")
    return p.parse_args(argv)

def main(argv=None):
    ns=parameters(argv)
    try:
        repo=Path(ns.repo_root).resolve(strict=True)
        project=(repo/"cps"/"AJ-CPS-M02A"/"firmware").resolve()
        aj.require(project.is_relative_to(repo),"Firmware project must be inside checkout")
        hashes=check_sources(project)
        backup=Path(ns.backup_dir).resolve(strict=True)
        aj.require(not backup.is_relative_to(repo),"Backup must be outside checkout")
        m=aj.verify_dir(backup,ns.expected_mac)
        aj.require(aj.MAC_RX.fullmatch(ns.expected_mac) is not None,"Invalid expected MAC")
        aj.require(ns.port.upper().startswith("COM") and ns.port[3:].isdigit(),"Invalid COM port")
        print("RELEASE INPUTS VERIFIED: S02/S03, provisioning-only source")
        print("BACKUP VERIFIED:",backup,m["sha256"])
        if not ns.upload:
            print("DRY RUN ONLY. No hardware contacted, no firmware written.")
            return 0
        aj.require(ns.confirm_load_disconnected,"Physically disconnect relay, motor and all loads/power before upload")
        aj.require(ns.confirm_nodemcuv2_target,"Confirm the collaborator's NodeMCU ESP8266 4 MB target before upload")
        pio=Path(ns.pio) if ns.pio else Path.home()/".platformio"/"penv"/"Scripts"/"pio.exe"
        aj.require(pio.is_file(),"PlatformIO executable not found")
        logdir=aj.private_root(repo)/("deploy-S02S03-"+aj.stamp())
        logdir.mkdir()
        print("Private deployment record:",logdir,flush=True)
        # Build without accessing serial first. Revalidate the exact inputs after the build.
        aj.run_logged([pio,"run","-e","nodemcuv2"],logdir/"build.log",cwd=project)
        check_sources(project)
        binfile=project/".pio"/"build"/"nodemcuv2"/"firmware.bin"
        aj.require(binfile.is_file() and binfile.stat().st_size>0,"Build image missing")
        image_hash=aj.sha(binfile)
        # Check the board on the requested port immediately before deployment.
        ident=aj.parse_probe(aj.run_logged(aj.tools(ns)+["flash_id"],logdir/"probe.log"))
        aj.expected(ns,ident)
        check_sources(project)
        aj.require(aj.sha(binfile)==image_hash,"Build image changed before upload")
        print("WRITING VERIFIED PROVISIONING RELEASE TO",ns.port,flush=True)
        print("The old firmware will be replaced. Do not unplug or swap the board.",flush=True)
        aj.run_logged([pio,"run","-e","nodemcuv2","-t","upload","--upload-port",ns.port],
                      logdir/"upload.log",cwd=project)
        check_sources(project)
        aj.require(aj.sha(binfile)==image_hash,"Build artifact changed during upload; inspect logs")
        aj.write_json(logdir/"manifest.json",{
            "state":"UPLOAD_COMMAND_SUCCEEDED","milestone":"AJ-CPS-M02A-S02/S03",
            "device":ident,"port":ns.port,"source_hashes_lf":hashes,
            "build_image_sha256":image_hash,"backup_dir":str(backup),
            "backup_sha256":m["sha256"],
            "actuation":"DISABLED_BY_RELEASE_DESIGN; physical isolation required",
            "runtime_verified":False})
        print("UPLOAD COMMAND SUCCEEDED. Provisioning runtime acceptance still pending.")
        print("DEPLOYMENT_LOG:",logdir)
        return 0
    except (ValueError,OSError,RuntimeError,KeyError) as ex:
        print("ERROR:",ex,file=sys.stderr)
        print("Stop and inspect; do not repeatedly upload or erase the board.",file=sys.stderr)
        return 1

if __name__=="__main__":
    sys.exit(main())
