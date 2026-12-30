"""Launch JMI home-PC client using packaged or already-built JMI JAR."""
from pathlib import Path
import shutil
import subprocess
import sys
ROOT = Path(__file__).resolve().parents[2]
jar = ROOT / "lib/jyaguchi-jmi-0.3.4.jar"
if not jar.is_file():
    jar = ROOT / "build/libs/jyaguchi-jmi-0.3.4.jar"
if not jar.is_file():
    subprocess.run([sys.executable, str(ROOT / "tools/python/build_jmi.py")], check=True, cwd=ROOT)
if not jar.is_file():
    jar = ROOT / "build/libs/jyaguchi-jmi-0.3.4.jar"
if not jar.is_file():
    raise SystemExit("JMI jar missing; run build_jmi.py")
java=shutil.which("java")
if not java:
    raise SystemExit("Java 21+ is required")
sys.exit(subprocess.call([java,"-cp",str(jar),"org.jyaguchi.jmi.remote.RemoteClientApp",str(ROOT)],cwd=ROOT))
