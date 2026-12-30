#!/usr/bin/env python3
"""Guarded source gate tests, no hardware."""
import shutil
import sys
import tempfile
import unittest
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT))
import deploy_s04 as d
class ReleaseTests(unittest.TestCase):
    def test_sources(self):
        self.assertEqual(len(d.check_sources(ROOT/"firmware")),5)
    def test_changed_file(self):
        with tempfile.TemporaryDirectory() as td:
            target=Path(td)/"firmware"
            shutil.copytree(ROOT/"firmware",target,ignore=shutil.ignore_patterns(".pio"))
            p=target/"src"/"main.cpp"
            p.write_bytes(p.read_bytes()+b"\n// changed\n")
            with self.assertRaises(ValueError):d.check_sources(target)
    def test_extra_source(self):
        with tempfile.TemporaryDirectory() as td:
            target=Path(td)/"firmware"
            shutil.copytree(ROOT/"firmware",target,ignore=shutil.ignore_patterns(".pio"))
            (target/"src"/"extra.cpp").write_text("void surprise(){}")
            with self.assertRaises(ValueError):d.check_sources(target)
    def test_windows_endings(self):
        with tempfile.TemporaryDirectory() as td:
            target=Path(td)/"firmware"
            shutil.copytree(ROOT/"firmware",target,ignore=shutil.ignore_patterns(".pio"))
            for p in d.APPROVED:
                f=target/p;f.write_bytes(f.read_bytes().replace(b"\r\n",b"\n").replace(b"\n",b"\r\n"))
            self.assertEqual(len(d.check_sources(target)),5)
if __name__=="__main__":unittest.main(verbosity=2)
