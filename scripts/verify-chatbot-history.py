#!/usr/bin/env python3
"""Verify frozen suites in their original layout without enabling legacy API runners."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[1]


def main():
    with tempfile.TemporaryDirectory(prefix="sunicoffee-chat-history-") as directory:
        target = Path(directory)
        for version in ("v1", "v2", "v3"):
            manifest = Path("evaluation/chatbot") / version / "LOCK.json"
            lock = json.loads((ROOT / manifest).read_text())
            paths = {manifest: ROOT / manifest}
            for name, expected in lock["sha256"].items():
                source = ROOT / name
                if not source.is_file():
                    source = ROOT / "evaluation/legacy" / name
                actual = hashlib.sha256(source.read_bytes()).hexdigest()
                if actual != expected:
                    raise ValueError("Frozen content changed: " + name)
                paths[Path(name)] = source
            for name, source in paths.items():
                dest = target / name
                dest.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(source, dest)
        sources = json.loads((ROOT / "data/knowledge/sources.v1.json").read_text())
        for source in sources["sources"]:
            name = source["location"]
            if not name.startswith("https://"):
                dest = target / name
                if not dest.exists():
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    shutil.copyfile(ROOT / name, dest)
        for name in ("verify-chatbot-baseline.py", "verify-chatbot-v2.py", "verify-chatbot-v3.py"):
            subprocess.run([sys.executable, str(target / "scripts" / name)], cwd=target, check=True)
    print("PASS: historical suites unchanged; legacy runners excluded from current Maven sources.")


if __name__ == "__main__":
    main()
