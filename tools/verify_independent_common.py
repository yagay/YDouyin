#!/usr/bin/env python3
"""Verify an independently checked-out, explicitly pinned public YCommon."""
import json
from pathlib import Path
import subprocess
import sys

root=Path(__file__).resolve().parent.parent
upstream=root/"common-independent"
lock=json.loads((root/"common-independent.lock.json").read_text())
def git(*args):
    return subprocess.check_output(["git","-C",str(upstream),*args],text=True).strip()
if not (upstream/".git").exists():
    raise SystemExit("Checkout locked YCommon into common-independent first")
if Path(git("rev-parse","--show-toplevel")).resolve()!=upstream.resolve():
    raise SystemExit("Not an independent YCommon checkout")
if git("rev-parse","HEAD")!=lock["commit"]:
    raise SystemExit("Independent YCommon commit differs from lock")
version=json.loads((upstream/"common-version.json").read_text())
for key in ("version","apiMajor","sourceLayout"):
    if version.get(key)!=lock[key]:
        raise SystemExit("Independent YCommon version mismatch: "+key)
if git("status","--porcelain","--untracked-files=all","--","common-ui/src","common-hook/src","common-media","common-build","common-version.json"):
    raise SystemExit("Independent YCommon has local source/build definition changes")
args=sys.argv[1:]
if len(set(args))!=len(args) or any(arg not in ("--aar","--mirror") for arg in args):
    raise SystemExit("Unknown or duplicate verification option")
if "--mirror" in args:
    # Compare tracked runtime and build inputs, not documentation or generated artifacts.
    def shared_files(base):
        names=subprocess.check_output(["git","-C",str(base),"ls-files","-z","--","common-ui/src","common-hook/src","common-media","common-build","common-version.json"]).decode("utf-8").split(chr(0))
        return {name for name in names if name and not name.lower().endswith(".md")}
    local=shared_files(root)
    pinned=shared_files(upstream)
    if local!=pinned:
        raise SystemExit("Common mirror file set differs: "+", ".join(sorted(local^pinned)))
    mismatched=[name for name in sorted(local) if (root/name).read_bytes()!=(upstream/name).read_bytes()]
    if mismatched:
        raise SystemExit("Common mirror contents differ: "+", ".join(mismatched))
    print("Verified common source/build mirror: "+str(len(local))+" files")
if "--aar" in args:
    subprocess.check_call([sys.executable,str(upstream/"common-build/aar_manifest.py"),"verify"])
print("Verified independent YCommon "+lock["version"]+" "+lock["commit"])
