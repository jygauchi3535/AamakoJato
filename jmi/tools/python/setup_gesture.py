"""Explicit one-time installation for local AI; does not start camera."""
import hashlib, os, subprocess, sys, urllib.request, venv, zipfile
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
MODEL=ROOT/"models/gesture_recognizer.task"
URL="https://storage.googleapis.com/mediapipe-models/gesture_recognizer/gesture_recognizer/float16/1/gesture_recognizer.task"
def main():
    if sys.version_info[:2] not in [(3,10),(3,11),(3,12)]:
        raise SystemExit("Use Python 3.10–3.12 (recommended 3.12).")
    env=ROOT/".venv"
    if not env.exists(): venv.EnvBuilder(with_pip=True).create(env)
    python=env/("Scripts/python.exe" if os.name=="nt" else "bin/python")
    subprocess.run([str(python),"-m","pip","install","mediapipe==0.10.21","opencv-contrib-python==4.11.0.86","numpy<2"],check=True)
    MODEL.parent.mkdir(exist_ok=True)
    if not MODEL.is_file():
        tmp=MODEL.with_suffix(".part")
        try:
            with urllib.request.urlopen(URL,timeout=60) as response, tmp.open("wb") as f:
                data=response.read(30_000_001)
                if len(data)>30_000_000:raise ValueError("Model too large")
                f.write(data)
            if not zipfile.is_zipfile(tmp):raise ValueError("Unexpected model bundle")
            tmp.replace(MODEL)
        finally:tmp.unlink(missing_ok=True)
    # Real model initialization and inference on a blank image, no hardware.
    script=ROOT/"tools/python/verify_gesture_backend.py"
    subprocess.run([str(python),str(script),str(MODEL)],check=True)
    print("Model SHA-256:",hashlib.sha256(MODEL.read_bytes()).hexdigest())
    print("JMI AI setup complete. Launch Aamako Jato normally.")
if __name__=="__main__":main()
