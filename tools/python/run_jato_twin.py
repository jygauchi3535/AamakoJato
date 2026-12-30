#!/usr/bin/env python3
"""Compile and verify the local Java simulation, then launch its Swing UI.
Standard library only; no network/install packages, no network package installation; relay bench applies only after explicit local arming.
"""
import argparse
from datetime import datetime, timezone
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "build" / "jato-twin-preview" / "classes"
CONF = ROOT / "config" / "twin-simulation.properties"

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--verify-only", action="store_true")
    p.add_argument("--render", action="store_true", help="Also render a synthetic preview PNG into build/")
    a=p.parse_args()
    source_dirs = ["platform/src/main/java","jmi/src/main/java","core/src/main/java","twin/src/main/java","ui/src/main/java","acoustics/src/main/java","api/src/main/java","tests/src/test/java"]
    sources = [str(f) for directory in source_dirs for f in sorted((ROOT/directory).rglob("*.java"))]
    if not sources: raise RuntimeError("No Java sources found.")
    java=shutil.which("java")
    if not java: raise RuntimeError("Java is required.")
    compiler=shutil.which("javac")
    compile_cmd=[compiler] if compiler else [java,"-m","jdk.compiler/com.sun.tools.javac.Main"]
    # Some Java 21 runtime images provide the compiler module but lack ct.sym.
    if compiler:
        version_flags=["--release","21"]
    else:
        v=subprocess.run([java,"-version"],capture_output=True,text=True).stderr
        if 'version "21.' not in v:
            raise RuntimeError("Install a JDK 21+ (javac) to build this preview.")
        version_flags=["-source","21","-target","21"]
    if OUTPUT.exists(): shutil.rmtree(OUTPUT)
    OUTPUT.mkdir(parents=True)
    logs=ROOT/"logs";logs.mkdir(exist_ok=True)
    stamp=datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%S-%fZ")
    log=logs/f"AJ-CPS-M02A-S05C-{stamp}.log"
    with log.open("w",encoding="utf-8") as f:
        def run(cmd,label):
            result=subprocess.run(cmd,cwd=ROOT,capture_output=True,text=True,encoding="utf-8",errors="replace")
            text=f"[{'PASS' if result.returncode==0 else 'FAIL'}] {label}\n{result.stdout}{result.stderr}"
            print(text,end="\n");f.write(text+"\n");f.flush()
            if result.returncode: raise RuntimeError(f"{label} failed; inspect {log}")
        run([sys.executable,str(ROOT/"jmi/tools/python/build_jmi.py")],"Independent JMI build and tests")
        run(compile_cmd+version_flags+["-encoding","UTF-8","-d",str(OUTPUT),*sources],"Java compilation")
        cmd=[java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.tests.PreviewVerifier",str(CONF)]
        if a.render: cmd.append(str(ROOT/"build"/"jato-twin-preview"/"preview.png"))
        run([java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.ui.LanguageCheck"],"Language and media")
        run([java,"-cp",str(OUTPUT),"org.jyaguchi.jato.tests.PlatformCheck"],"Portable profiles")
        run([java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.ui.MultimodalInteractionVerifier"],"End-to-end multimodal interaction with actual application adapter")
        run([java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.ui.RemoteInteractionVerifier"],"Remote interaction over loopback with actual application adapter")
        run(cmd,"Headless simulation and UI verification")
        cps=[java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.ui.CpsPresenceVerifier"]
        if a.render: cps.append(str(ROOT/"build"/"jato-twin-preview"/"physical-cps.png"))
        run(cps,"Physical CPS observation UI verification")
        run([java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.ui.BenchModeVerifier"],"Bench operation modes and command acknowledgement (software only)")
        fleet=[java,"-Djava.awt.headless=true","-cp",str(OUTPUT),"org.jyaguchi.jato.tests.FleetVerifier",str(CONF),str(ROOT/"config"/"fleet-demo.properties")]
        if a.render: fleet.append(str(ROOT/"build"/"jato-twin-preview"/"fleet"))
        run(fleet,"Registry, binding, synthesis, builder, culture, assembly and synchronized console verification")
    print("Verification log:",log)
    if not a.verify_only:
        print("Launching JatoTwin; three operation modes; isolated relay bench only.")
        return subprocess.call([java,"-cp",str(OUTPUT),"org.jyaguchi.jato.ui.JatoTwinApp",str(CONF)],cwd=ROOT)
    return 0
if __name__=="__main__":
    try: sys.exit(main())
    except (RuntimeError,OSError) as exc:
        print(exc,file=sys.stderr);sys.exit(1)
