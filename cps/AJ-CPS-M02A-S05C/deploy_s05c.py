#!/usr/bin/env python3
"""Controlled deployment gate for the exact S05C isolated relay-bench firmware release."""
import argparse
import datetime as dt
import hashlib
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "AJ-CPS-Tools"))
import aj_cps as aj

# Hashes of the released build inputs, normalized to LF for Windows Git checkouts.
APPROVED = {'platformio.ini': '5b102820dddb655123d06d1a9cf3dbda4cada35009c28c21f867ab003577db40', 'include/BenchOutput.h': 'dcfbebc70c37be86e4880317030b5478aff7c7be61765f5c113943a530b3f4d3', 'include/PresenceClient.h': '6bc0bc12b81c600b17e540fe84e2cc4ebe4d3bb9eac80b40cf950f83fbdf1c35', 'include/PresenceProtocol.h': '6fbaf219a18046ad9d9d61a1288fb5255ec53f32ca02921e50286ea7fe551c8a', 'include/ProvisioningConfig.h': '1fcc970a7668962f8818d69468431b67dc3e1f4756eb2376c53e84b01faf5793', 'src/main.cpp': '89b31ccb13f680460bbe9eab0f94b65eebb8318f857ea11586152e45aa454008'}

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
    p.add_argument("--confirm-current-s05b-backup",action="store_true")
    p.add_argument("--upload",action="store_true",help="Actually write flash. Without this flag, validate local files only.")
    return p.parse_args(argv)

def main(argv=None):
    ns=parameters(argv)
    try:
        repo=Path(ns.repo_root).resolve(strict=True)
        project=(repo/"cps"/"AJ-CPS-M02A-S05C"/"firmware").resolve()
        aj.require(project.is_relative_to(repo),"Firmware project must be inside checkout")
        hashes=check_sources(project)
        backup=Path(ns.backup_dir).resolve(strict=True)
        aj.require(not backup.is_relative_to(repo),"Backup must be outside checkout")
        m=aj.verify_dir(backup,ns.expected_mac)
        aj.require(aj.MAC_RX.fullmatch(ns.expected_mac) is not None,"Invalid expected MAC")
        aj.require(ns.port.upper().startswith("COM") and ns.port[3:].isdigit(),"Invalid COM port")
        print("RELEASE INPUTS VERIFIED: S05C, isolated D5 relay bench only")
        print("BACKUP VERIFIED:",backup,m["sha256"])
        if not ns.upload:
            print("DRY RUN ONLY. No hardware contacted, no firmware written.")
            return 0
        created=dt.datetime.fromisoformat(m["created_at"]); now=dt.datetime.now().astimezone()
        aj.require(created.tzinfo is not None and dt.timedelta(0)<=now-created<=dt.timedelta(hours=2),"Backup must be from the last two hours")
        aj.require(ns.confirm_current_s05b_backup,"Confirm a fresh backup of the currently installed S05B firmware and saved profile")
        aj.require(ns.confirm_load_disconnected,"Physically isolate motor, 24 V controller supply and relay load side; disconnect relay input during upload if practicable")
        aj.require(ns.confirm_nodemcuv2_target,"Confirm the collaborator's NodeMCU ESP8266 4 MB target before upload")
        pio=Path(ns.pio) if ns.pio else Path.home()/".platformio"/"penv"/"Scripts"/"pio.exe"
        aj.require(pio.is_file(),"PlatformIO executable not found")
        logdir=aj.private_root(repo)/("deploy-S05C-"+aj.stamp())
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
        print("WRITING S05C ISOLATED RELAY BENCH RELEASE TO",ns.port,flush=True)
        print("The old firmware will be replaced. Do not unplug or swap the board.",flush=True)
        aj.run_logged([pio,"run","-e","nodemcuv2","-t","upload","--upload-port",ns.port],
                      logdir/"upload.log",cwd=project)
        check_sources(project)
        aj.require(aj.sha(binfile)==image_hash,"Build artifact changed during upload; inspect logs")
        aj.write_json(logdir/"manifest.json",{
            "state":"UPLOAD_COMMAND_SUCCEEDED","milestone":"AJ-CPS-M02A-S05C",
            "device":ident,"port":ns.port,"source_hashes_lf":hashes,
            "build_image_sha256":image_hash,"backup_dir":str(backup),
            "backup_sha256":m["sha256"],
            "actuation":"LOCAL_ARM_SINGLE_60S_GPIO14_RELAY_BENCH; physical load isolation required",
            "runtime_verified":False})
        print("UPLOAD COMMAND SUCCEEDED. Unloaded relay runtime acceptance still pending; motor connection prohibited.")
        print("DEPLOYMENT_LOG:",logdir)
        return 0
    except (ValueError,OSError,RuntimeError,KeyError) as ex:
        print("ERROR:",ex,file=sys.stderr)
        print("Stop and inspect; do not repeatedly upload or erase the board.",file=sys.stderr)
        return 1

if __name__=="__main__":
    sys.exit(main())
