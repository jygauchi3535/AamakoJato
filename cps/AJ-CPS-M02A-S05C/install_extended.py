#!/usr/bin/env python3
"""Guarded additive S05C extended isolated bench patch for the exact dev.27 baseline."""
import argparse, datetime as dt, hashlib, json, shutil, subprocess, sys
from pathlib import Path
HERE=Path(__file__).resolve().parent
def digest(p):
    return hashlib.sha256(p.read_bytes().replace(b"\r\n",b"\n")).hexdigest()
def require(ok,msg):
    if not ok:raise ValueError(msg)
def run(repo,args):
    p=subprocess.run(["git",*args],cwd=repo,text=True,capture_output=True)
    require(p.returncode==0,p.stderr.strip() or p.stdout.strip() or "Git failed")
    return p.stdout.strip()
def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--repo-root",default=str(HERE.parents[1]))
    p.add_argument("--apply",action="store_true",help="Apply checked patch; default dry-run only")
    a=p.parse_args()
    try:
        repo=Path(a.repo_root).resolve(strict=True)
        require(Path(run(repo,["rev-parse","--show-toplevel"])).resolve()==repo,"Expected Git repository root")
        m=json.loads((HERE/"extended-manifest.json").read_text())
        patch=HERE/"extended.patch"
        require(digest(patch)==m["patch_sha256"],"Patch digest mismatch")
        states=[]
        for rel,h in m["files"].items():
            f=repo/rel
            require(f.resolve().is_relative_to(repo) and not f.is_symlink(),"Unsafe path: "+rel)
            if f.exists():require(f.is_file(),"Not a regular file: "+rel)
            actual=digest(f) if f.exists() else None
            if actual==h["before"]:states.append("before")
            elif actual==h["after"]:states.append("after")
            else:raise ValueError("Baseline or local edit mismatch: "+rel+"; do not overwrite")
        if all(s=="after" for s in states):
            print("S05C extended bench already installed; no changes.");return 0
        require(all(s=="before" for s in states),"Partial or inconsistent installation; inspect before retrying")
        # Verify exact source contents BEFORE allowing Git to tolerate checkout line endings.
        args=["apply","--ignore-space-change"]
        run(repo,args+["--check",str(patch)])
        print("BASELINE AND PATCH VERIFIED:",m["baseline"])
        print("Affected source paths:",len(states))
        if not a.apply:
            print("DRY RUN: no files changed. Add --apply to install.");return 0
        backup=repo.parent/"backups"/"cps"/("extended-before-"+dt.datetime.now().strftime("%Y%m%d-%H%M%S-%f"))
        require(not backup.resolve().is_relative_to(repo),"Backup must be outside checkout")
        backup.mkdir(parents=True)
        for rel,h in m["files"].items():
            if h["before"] is not None:
                dest=backup/rel;dest.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(repo/rel,dest)
        shutil.copy2(HERE/"extended-manifest.json",backup/"extended-manifest.json")
        print("Previous source preserved:",backup,flush=True)
        run(repo,args+[str(patch)])
        for rel,h in m["files"].items():require(digest(repo/rel)==h["after"],"Post-update hash mismatch: "+rel)
        print("S05C EXTENDED BENCH INSTALLED. No firmware, Git stage/commit/push or launch performed.")
        return 0
    except (ValueError,OSError,KeyError) as e:
        print("ERROR:",e,file=sys.stderr);return 1
if __name__=="__main__":sys.exit(main())
