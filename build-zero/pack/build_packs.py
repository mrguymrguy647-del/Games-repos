#!/usr/bin/env python3
"""
Packs the Build Zero mods into two modpack files. Every mod in this pack was written for it,
so the jars go straight into the packs (no downloads at install time):

  BuildZero-<version>-CurseForge.zip   import in the CurseForge app (Create Custom Profile > Import)
  BuildZero-<version>.mrpack           import in Modrinth App, Prism Launcher, ATLauncher...
"""
import argparse
import glob
import json
import os
import zipfile


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--jars", required=True, help="folder with the built mod jars")
    ap.add_argument("--overrides", required=True)
    ap.add_argument("--forge", required=True)
    ap.add_argument("--version", required=True)
    ap.add_argument("--out", required=True)
    args = ap.parse_args()

    jars = sorted(glob.glob(os.path.join(args.jars, "*.jar")))
    if len(jars) != 3:
        raise SystemExit(f"expected 3 mod jars, found {len(jars)}: {jars}")
    os.makedirs(args.out, exist_ok=True)

    def add_overrides(z):
        for jar in jars:
            z.write(jar, f"overrides/mods/{os.path.basename(jar)}")
        for root, _, names in os.walk(args.overrides):
            for name in names:
                full = os.path.join(root, name)
                rel = os.path.relpath(full, args.overrides).replace(os.sep, "/")
                z.write(full, f"overrides/{rel}")

    cf_manifest = {
        "minecraft": {"version": "1.20.1", "modLoaders": [{"id": f"forge-{args.forge}", "primary": True}]},
        "manifestType": "minecraftModpack",
        "manifestVersion": 1,
        "name": "Build Zero",
        "version": args.version,
        "author": "mrguymrguy647-del & Claude",
        "files": [],
        "overrides": "overrides",
    }
    cf_path = os.path.join(args.out, f"BuildZero-{args.version}-CurseForge.zip")
    with zipfile.ZipFile(cf_path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("manifest.json", json.dumps(cf_manifest, indent=2))
        add_overrides(z)

    mr_index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": args.version,
        "name": "Build Zero",
        "summary": "The first build. The one that was deleted. You are playing the copy that survived.",
        "files": [],
        "dependencies": {"minecraft": "1.20.1", "forge": args.forge},
    }
    mr_path = os.path.join(args.out, f"BuildZero-{args.version}.mrpack")
    with zipfile.ZipFile(mr_path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(mr_index, indent=2))
        add_overrides(z)

    for path in (cf_path, mr_path):
        print(f"wrote {path} ({os.path.getsize(path) // 1024} KB)")


if __name__ == "__main__":
    main()
