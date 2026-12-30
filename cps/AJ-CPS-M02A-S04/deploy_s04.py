#!/usr/bin/env python3
"""Controlled deployment gate for the exact S04 non-actuating network-presence release."""
import argparse
import hashlib
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "AJ-CPS-Tools"))
import aj_cps as aj

# Hashes of the released build inputs, normalized to LF for Windows Git checkouts.
APPROVED = {
    "platformio.ini": "180a17a47da920329c0b4b7bad80617ae80ac99e8981d4dca4aebbe58092db79",
    "src/main.cpp": "e18acf7d60ce4d12708eee3da14bba02a92f86cb93b83799e9dce27fd47cd491",
    "include/ProvisioningConfig.h": "1fcc970a7668962f8818d69468431b67dc3e1f4756eb2376c53e84b01faf5793",
    "include/PresenceProtocol.h": "6fbaf219a18046ad9d9d61a1288fb5255ec53f32ca02921e50286ea7fe551c8a",
    "include/PresenceClient.h": "94960d7303483a85881812653c4703d3e436797c349384a09b1f49905891e9b7",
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
    p.add_argument("--confirm-current-provisioning-backup",action="store_true")
    p.add_argument("--upload",action="store_true",help="Actually write flash. Without this flag, validate local files only.")
    return p.parse_args(argv)

def main(argv=None):
    ns=parameters(argv)
    try:
        repo=Path(ns.repo_root).resolve(strict=True)
        project=(repo/"cps"/"AJ-CPS-M02A-S04"/"firmware").resolve()
        aj.require(project.is_relative_to(repo),"Firmware project must be inside checkout")
        hashes=check_sources(project)
        backup=Path(ns.backup_dir).resolve(strict=True)
        aj.require(not backup.is_relative_to(repo),"Backup must be outside checkout")
        m=aj.verify_dir(backup,ns.expected_mac)
        aj.require(aj.MAC_RX.fullmatch(ns.expected_mac) is not None,"Invalid expected MAC")
        aj.require(ns.port.upper().startswith("COM") and ns.port[3:].isdigit(),"Invalid COM port")
        print("RELEASE INPUTS VERIFIED: S04, network presence only")
        print("BACKUP VERIFIED:",backup,m["sha256"])
        if not ns.upload:
            print("DRY RUN ONLY. No hardware contacted, no firmware written.")
            return 0
        aj.require(ns.confirm_current_provisioning_backup,"Confirm a fresh backup of the currently installed S02/S03 provisioning firmware and profile")
        aj.require(ns.confirm_load_disconnected,"Physically disconnect relay, motor and all loads/power before upload")
        aj.require(ns.confirm_nodemcuv2_target,"Confirm the collaborator's NodeMCU ESP8266 4 MB target before upload")
        pio=Path(ns.pio) if ns.pio else Path.home()/".platformio"/"penv"/"Scripts"/"pio.exe"
        aj.require(pio.is_file(),"PlatformIO executable not found")
        logdir=aj.private_root(repo)/("deploy-S04-"+aj.stamp())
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
        print("WRITING VERIFIED S04 PRESENCE RELEASE TO",ns.port,flush=True)
        print("The old firmware will be replaced. Do not unplug or swap the board.",flush=True)
        aj.run_logged([pio,"run","-e","nodemcuv2","-t","upload","--upload-port",ns.port],
                      logdir/"upload.log",cwd=project)
        check_sources(project)
        aj.require(aj.sha(binfile)==image_hash,"Build artifact changed during upload; inspect logs")
        aj.write_json(logdir/"manifest.json",{
            "state":"UPLOAD_COMMAND_SUCCEEDED","milestone":"AJ-CPS-M02A-S04",
            "device":ident,"port":ns.port,"source_hashes_lf":hashes,
            "build_image_sha256":image_hash,"backup_dir":str(backup),
            "backup_sha256":m["sha256"],
            "actuation":"DISABLED_BY_RELEASE_DESIGN; physical isolation required",
            "runtime_verified":False})
        print("UPLOAD COMMAND SUCCEEDED. Network presence runtime acceptance still pending.")
        print("DEPLOYMENT_LOG:",logdir)
        return 0
    except (ValueError,OSError,RuntimeError,KeyError) as ex:
        print("ERROR:",ex,file=sys.stderr)
        print("Stop and inspect; do not repeatedly upload or erase the board.",file=sys.stderr)
        return 1

if __name__=="__main__":
    sys.exit(main())
