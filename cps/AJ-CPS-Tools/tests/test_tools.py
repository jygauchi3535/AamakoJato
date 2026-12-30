"""Mock-based tests. No serial port, flash operation or network invoked."""
import contextlib
import hashlib
import importlib.util
import io
import json
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

S=Path(__file__).resolve().parents[1]/"aj_cps.py"
spec=importlib.util.spec_from_file_location("aj_cps",S)
aj=importlib.util.module_from_spec(spec)
spec.loader.exec_module(aj)

MAC="8c:aa:b5:04:70:4a"
PROBE="""esptool.py v3.0
Chip is ESP8266EX
MAC: 8c:aa:b5:04:70:4a
Detected flash size: 4MB
"""

class TestTools(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.parent=Path(self.tmp.name)
        self.repo=self.parent/"v2.0"
        (self.repo/"cps").mkdir(parents=True)
        self.mock=self.parent/"mock_esptool.py"
        self.mock.write_text("""import sys
from pathlib import Path
if 'flash_id' in sys.argv:
    print('esptool.py v3.0')
    print('Chip is ESP8266EX')
    print('MAC: 8c:aa:b5:04:70:4a')
    print('Detected flash size: 4MB')
elif 'read_flash' in sys.argv:
    Path(sys.argv[-1]).write_bytes(b'J'*(4*1024*1024))
else:
    sys.exit(4)
""",encoding="utf-8")
    def tearDown(self): self.tmp.cleanup()
    def call(self,*args):
        with contextlib.redirect_stdout(io.StringIO()),contextlib.redirect_stderr(io.StringIO()):
            return aj.main(["--repo-root",str(self.repo),*args])
    def backup_args(self,mac=MAC):
        return ("backup","--port","COM3","--expected-mac",mac,"--confirm-load-disconnected",
                "--esptool-python",sys.executable,"--esptool",str(self.mock))
    def test_probe_parse(self):
        self.assertEqual(aj.parse_probe(PROBE)["flash_bytes"],4194304)
    def test_wrong_chip(self):
        with self.assertRaises(ValueError): aj.parse_probe(PROBE.replace("ESP8266EX","ESP32"))
    def test_wrong_size(self):
        with self.assertRaises(ValueError): aj.parse_probe(PROBE.replace("4MB","2MB"))
    def test_confirmation_required(self):
        self.assertEqual(self.call("backup","--port","COM3","--expected-mac",MAC),1)
    def test_backup_and_verify(self):
        self.assertEqual(self.call(*self.backup_args()),0)
        manifests=list((self.parent/"backups"/"cps").glob("firmware-*/manifest.json"))
        self.assertEqual(len(manifests),1)
        d=manifests[0].parent
        self.assertEqual(aj.verify_dir(d,MAC)["sha256"],hashlib.sha256(b"J"*4194304).hexdigest())
        self.assertEqual(self.call("verify-backup","--directory",str(d),"--expected-mac",MAC),0)
        (d/"verification.bin").write_bytes(b"K"*4194304)
        self.assertEqual(self.call("verify-backup","--directory",str(d)),1)
    def test_mac_mismatch_no_backup(self):
        self.assertEqual(self.call(*self.backup_args("00:00:00:00:00:00")),1)
        self.assertFalse(list((self.parent/"backups"/"cps").glob("firmware-*/manifest.json")))
        self.assertFalse(list((self.parent/"backups"/"cps").glob("firmware-*/*.bin")))
    def test_read_mismatch_not_verified(self):
        s=self.mock.read_text(encoding="utf-8").replace("b'J'*(4*1024*1024)","(b'J' if 'original.bin' in sys.argv[-1] else b'K')*(4*1024*1024)")
        self.mock.write_text(s,encoding="utf-8")
        self.assertEqual(self.call(*self.backup_args()),1)
        self.assertFalse(list((self.parent/"backups"/"cps").glob("firmware-*/manifest.json")))
    def z(self,name,files):
        p=self.parent/name
        with zipfile.ZipFile(p,"w") as z:
            for n,data in files.items(): z.writestr(n,data)
        return p
    def install(self,p,*extra):
        return self.call("install-update","--milestone","AJ-CPS-M02A","--zip",str(p),"--sha256",aj.sha(p),*extra)
    def test_install_and_replace(self):
        z=self.z("a.zip",{"AJ-CPS-M02A/README.md":"old"})
        self.assertEqual(self.install(z),0)
        dest=self.repo/"cps"/"AJ-CPS-M02A"/"README.md"
        self.assertEqual(dest.read_text(),"old")
        z=self.z("b.zip",{"AJ-CPS-M02A/README.md":"new"})
        self.assertEqual(self.install(z),1)
        self.assertEqual(dest.read_text(),"old")
        self.assertEqual(self.install(z,"--replace"),0)
        self.assertEqual(dest.read_text(),"new")
        old=list((self.parent/"backups"/"cps").glob("AJ-CPS-M02A-before-*/README.md"))
        self.assertEqual(len(old),1)
        self.assertEqual(old[0].read_text(),"old")
    def test_reject_traversal(self):
        z=self.z("a.zip",{"AJ-CPS-M02A/../evil":"bad"})
        self.assertEqual(self.install(z),1)
        self.assertFalse((self.repo/"cps"/"AJ-CPS-M02A").exists())
    def test_reject_wrong_root(self):
        z=self.z("a.zip",{"other/README.md":"bad"})
        self.assertEqual(self.install(z),1)
    def test_reject_bad_hash(self):
        z=self.z("a.zip",{"AJ-CPS-M02A/README.md":"data"})
        self.assertEqual(self.call("install-update","--milestone","AJ-CPS-M02A","--zip",str(z),"--sha256","0"*64),1)
    def test_reject_git_metadata(self):
        z=self.z("a.zip",{"AJ-CPS-M02A/.git/config":"bad"})
        self.assertEqual(self.install(z),1)
    def test_reject_windows_reserved_names(self):
        z=self.z("a.zip",{"AJ-CPS-M02A/CON.txt":"bad"})
        self.assertEqual(self.install(z),1)
    def test_reject_case_duplicate(self):
        z=self.z("a.zip",{"AJ-CPS-M02A/A.txt":"a","AJ-CPS-M02A/a.txt":"b"})
        self.assertEqual(self.install(z),1)
    def test_safe_reject_before_replace(self):
        good=self.z("a.zip",{"AJ-CPS-M02A/README.md":"old"})
        self.assertEqual(self.install(good),0)
        bad=self.z("b.zip",{"AJ-CPS-M02A/.git/config":"bad"})
        self.assertEqual(self.install(bad,"--replace"),1)
        self.assertEqual((self.repo/"cps"/"AJ-CPS-M02A"/"README.md").read_text(),"old")

if __name__=="__main__": unittest.main(verbosity=2)
