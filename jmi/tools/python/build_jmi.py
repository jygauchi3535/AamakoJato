"""Build and test JMI without an application, no network required."""
from pathlib import Path
import argparse, subprocess, shutil, zipfile, os
ROOT = Path(__file__).resolve().parents[2]
def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--platform-source", type=Path, default=None)
    args=parser.parse_args()
    platform=args.platform_source or ROOT/"platform/src/main/java"
    if not platform.is_dir():
        platform=ROOT.parent/"platform/src/main/java"
    build=ROOT/"build"
    out=build/"classes"
    if out.exists(): shutil.rmtree(out)
    out.mkdir(parents=True)
    sources=sorted((ROOT/"src/main/java").rglob("*.java"))+sorted(platform.rglob("*.java"))
    if not sources: raise SystemExit("Missing JMI sources")
    javac=shutil.which("javac")
    compiler=[javac,"--release","21"] if javac else ["java","-m","jdk.compiler/com.sun.tools.javac.Main","-source","21","-target","21"]
    subprocess.run(compiler+["-encoding","UTF-8","-d",str(out),*map(str,sources)],check=True,cwd=ROOT)
    libs=build/"libs";libs.mkdir(exist_ok=True)
    files=list(out.rglob("*.class"))
    def jar(name, selected):
        with zipfile.ZipFile(libs/name,"w",compression=zipfile.ZIP_DEFLATED) as z:
            z.writestr(zipfile.ZipInfo("META-INF/MANIFEST.MF"),"Manifest-Version: 1.0\r\nImplementation-Version: 0.1.0\r\n\r\n")
            for f in sorted(selected):
                z.writestr(zipfile.ZipInfo(f.relative_to(out).as_posix()),f.read_bytes())
    jar("jyaguchi-jmi-0.1.0.jar",files)
    for component in ("core","i18n","deployment","media","voice","gesture","ui"):
        prefix="org/jyaguchi/jmi/"+component+"/"
        jar("jmi-"+component+"-0.1.0.jar",[f for f in files if f.relative_to(out).as_posix().startswith(prefix)])
    if any(f.relative_to(out).as_posix().startswith("org/jyaguchi/platform/") for f in files):
        jar("jyaguchi-platform-0.1.0.jar",[f for f in files if f.relative_to(out).as_posix().startswith("org/jyaguchi/platform/")])
    tests=sorted((ROOT/"tests").rglob("*.java"))
    testout=build/"test-classes"
    if testout.exists(): shutil.rmtree(testout)
    testout.mkdir()
    jarpath=libs/"jyaguchi-jmi-0.1.0.jar"
    subprocess.run(compiler+["-encoding","UTF-8","-cp",str(jarpath),"-d",str(testout),*map(str,tests)],check=True,cwd=ROOT)
    subprocess.run(["java","-Djava.awt.headless=true","-cp",os.pathsep.join(map(str,[jarpath,testout])),"org.jyaguchi.jmi.tests.JmiVerifier",str(ROOT)],check=True,cwd=ROOT)
    print("JMI 0.1.0 JARs:",libs)
if __name__=="__main__": main()
