"""Build just the shared Java classes without compiling Jato."""
from pathlib import Path
import shutil, subprocess, tempfile, zipfile
root=Path(__file__).resolve().parents[2]
build=root/'build'
build.mkdir(exist_ok=True)
sources=sorted((root/'platform/src/main/java').rglob('*.java'))
if not sources: raise SystemExit('Missing platform sources')
compiler=shutil.which('javac')
cmd=[compiler,'--release','21'] if compiler else ['java','-m','jdk.compiler/com.sun.tools.javac.Main','-source','21','-target','21']
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(cmd+['-encoding','UTF-8','-d',tmp,*map(str,sources)],check=True)
    with zipfile.ZipFile(build/'jyaguchi-platform.jar','w') as out:
        for f in sorted(Path(tmp).rglob('*.class')):
            out.writestr(zipfile.ZipInfo(f.relative_to(tmp).as_posix()),f.read_bytes())
print(build/'jyaguchi-platform.jar')
