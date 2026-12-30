"""Run the independent JMI client from the Aamako Jato project root."""
from pathlib import Path
import subprocess
import sys
root = Path(__file__).resolve().parents[2]
script = root / "jmi" / "tools" / "python" / "run_remote_client.py"
if not script.is_file():
    raise SystemExit("JMI launcher missing; install the complete AJ-M02-S02L4E package.")
sys.exit(subprocess.call([sys.executable, str(script)], cwd=root))
