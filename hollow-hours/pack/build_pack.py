#!/usr/bin/env python3
"""
Builds the Hollow Hours .mrpack (Modrinth modpack format).

Resolves every mod in mods.json to its newest Forge 1.20.1 file on Modrinth, pulls in required
dependencies, downloads and hash-checks every jar (so the CI test runs the exact pack), and writes:

  out/HollowHours-<version>.mrpack   the modpack (Modrinth App, Prism Launcher, ATLauncher...)
  out/client-mods/                   every jar, for the client launch test
  out/server-mods/                   jars that belong on a server, for the server launch test
  out/report.md                      what was picked and why
"""
import argparse
import hashlib
import json
import os
import shutil
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import zipfile

API = "https://api.modrinth.com/v2"
UA = "mrguymrguy647-del/games-repos (hollow-hours modpack builder; GitHub Actions)"
FORGE_PROMOS = "https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"


def http_json(url):
    for attempt in range(6):
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                return json.load(resp)
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return None
            if e.code in (429, 500, 502, 503, 504):
                time.sleep(5 * (attempt + 1))
                continue
            raise
        except (urllib.error.URLError, TimeoutError):
            time.sleep(3 * (attempt + 1))
    raise RuntimeError(f"giving up on {url}")


def download(url, dest, sha512):
    for attempt in range(5):
        req = urllib.request.Request(url, headers={"User-Agent": UA})
        try:
            with urllib.request.urlopen(req, timeout=120) as resp, open(dest, "wb") as f:
                shutil.copyfileobj(resp, f)
            digest = hashlib.sha512(open(dest, "rb").read()).hexdigest()
            if digest != sha512:
                raise RuntimeError(f"hash mismatch for {url}")
            return
        except Exception as e:  # noqa: BLE001 - retry anything network related
            print(f"  retry download {url}: {e}")
            time.sleep(3 * (attempt + 1))
    raise RuntimeError(f"could not download {url}")


def forge_version(mc):
    promos = http_json(FORGE_PROMOS)["promos"]
    return promos.get(f"{mc}-latest") or promos[f"{mc}-recommended"]


class Resolver:
    def __init__(self, mc, loader):
        self.mc = mc
        self.loader = loader
        self.by_project = {}
        self.notes = []
        self.incompatible = []

    def compatible_versions(self, project_id):
        query = urllib.parse.urlencode({
            "loaders": json.dumps([self.loader]),
            "game_versions": json.dumps([self.mc]),
        })
        return http_json(f"{API}/project/{project_id}/version?{query}") or []

    @staticmethod
    def pick(versions):
        for kind in ("release", "beta", "alpha"):
            for v in versions:
                if v["version_type"] == kind:
                    return v
        return None

    def version_ok(self, v):
        return v and self.loader in v["loaders"] and self.mc in v["game_versions"]

    def add(self, project_ref, reason, pinned_version_id=None):
        project = http_json(f"{API}/project/{project_ref}")
        if not project:
            return None
        pid = project["id"]
        if pid in self.by_project:
            return self.by_project[pid]
        version = None
        if pinned_version_id:
            pinned = http_json(f"{API}/version/{pinned_version_id}")
            if self.version_ok(pinned):
                version = pinned
        if version is None:
            version = self.pick(self.compatible_versions(pid))
        if version is None:
            self.notes.append(f"- `{project['slug']}` has no Forge {self.mc} file ({reason})")
            return None
        files = version["files"]
        primary = next((f for f in files if f.get("primary")), files[0])
        info = {
            "project_id": pid,
            "slug": project["slug"],
            "title": project["title"],
            "version": version["version_number"],
            "version_type": version["version_type"],
            "client_side": project.get("client_side", "required"),
            "server_side": project.get("server_side", "required"),
            "file": primary,
            "reason": reason,
            "deps": version.get("dependencies", []),
        }
        self.by_project[pid] = info
        for dep in info["deps"]:
            kind = dep.get("dependency_type")
            dep_pid = dep.get("project_id")
            if kind == "required":
                if dep_pid is None and dep.get("version_id"):
                    dv = http_json(f"{API}/version/{dep['version_id']}")
                    dep_pid = dv["project_id"] if dv else None
                if dep_pid:
                    got = self.add(dep_pid, f"needed by {project['title']}", dep.get("version_id"))
                    if got is None:
                        self.notes.append(f"- WARNING: {project['title']} needs `{dep_pid}`, which has no Forge {self.mc} file")
            elif kind == "incompatible" and dep_pid:
                self.incompatible.append((pid, dep_pid))
        return info


def env_of(info):
    client = "unsupported" if info["client_side"] == "unsupported" else "required"
    if info["server_side"] == "unsupported":
        server = "unsupported"
    elif info["server_side"] == "required":
        server = "required"
    else:
        server = "optional"
    return {"client": client, "server": server}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--spec", required=True)
    ap.add_argument("--mod-jar", required=True, help="the compiled Hollow Hours core jar")
    ap.add_argument("--overrides", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--pack-version", default="1.0.0")
    args = ap.parse_args()

    spec = json.load(open(args.spec))
    mc, loader = spec["minecraft"], spec["loader"]
    os.makedirs(args.out, exist_ok=True)
    forge = forge_version(mc)
    print(f"Minecraft {mc}, Forge {forge}")

    resolver = Resolver(mc, loader)
    picked, missing = [], []
    for entry in spec["mods"]:
        info = None
        for candidate in entry["candidates"]:
            info = resolver.add(candidate, f"{entry['group']}: {entry['name']}")
            if info:
                break
        if info:
            picked.append((entry, info))
            print(f"  OK   {entry['name']:<40} -> {info['slug']} {info['version']} ({info['version_type']})")
        else:
            missing.append(entry)
            print(f"  MISS {entry['name']:<40} (tried {', '.join(entry['candidates'])})")

    resolved_ids = set(resolver.by_project)
    clashes = [(a, b) for a, b in resolver.incompatible if a in resolved_ids and b in resolved_ids]

    client_dir = os.path.join(args.out, "client-mods")
    server_dir = os.path.join(args.out, "server-mods")
    for d in (client_dir, server_dir):
        shutil.rmtree(d, ignore_errors=True)
        os.makedirs(d)

    files = []
    for info in sorted(resolver.by_project.values(), key=lambda i: i["slug"]):
        f = info["file"]
        env = env_of(info)
        dest = os.path.join(client_dir, f["filename"])
        download(f["url"], dest, f["hashes"]["sha512"])
        if env["server"] != "unsupported":
            shutil.copy(dest, os.path.join(server_dir, f["filename"]))
        files.append({
            "path": f"mods/{f['filename']}",
            "hashes": {"sha1": f["hashes"]["sha1"], "sha512": f["hashes"]["sha512"]},
            "env": env,
            "downloads": [f["url"]],
            "fileSize": f["size"],
        })

    index = {
        "formatVersion": 1,
        "game": "minecraft",
        "versionId": args.pack_version,
        "name": spec["name"],
        "summary": spec["summary"],
        "files": files,
        "dependencies": {"minecraft": mc, "forge": forge},
    }

    mod_jar_name = os.path.basename(args.mod_jar)
    shutil.copy(args.mod_jar, os.path.join(client_dir, mod_jar_name))
    shutil.copy(args.mod_jar, os.path.join(server_dir, mod_jar_name))

    pack_path = os.path.join(args.out, f"HollowHours-{args.pack_version}.mrpack")
    with zipfile.ZipFile(pack_path, "w", zipfile.ZIP_DEFLATED) as z:
        z.writestr("modrinth.index.json", json.dumps(index, indent=2))
        z.write(args.mod_jar, f"overrides/mods/{mod_jar_name}")
        for root, _, names in os.walk(args.overrides):
            for name in names:
                full = os.path.join(root, name)
                rel = os.path.relpath(full, args.overrides).replace(os.sep, "/")
                z.write(full, f"overrides/{rel}")

    with open(os.path.join(args.out, "forge_version.txt"), "w") as f:
        f.write(forge)

    lines = [f"# Hollow Hours {args.pack_version}", "", f"Minecraft {mc} + Forge {forge}", "",
             "| Mod | Version | Type | Client | Server | Why |", "|---|---|---|---|---|---|"]
    for info in sorted(resolver.by_project.values(), key=lambda i: i["title"].lower()):
        env = env_of(info)
        lines.append(f"| {info['title']} (`{info['slug']}`) | {info['version']} | {info['version_type']} | "
                     f"{env['client']} | {env['server']} | {info['reason']} |")
    lines.append(f"| Hollow Hours Core | {args.pack_version} | release | required | required | the custom core |")
    if missing:
        lines += ["", "## Not found for Forge " + mc]
        lines += [f"- {m['name']} (tried {', '.join(m['candidates'])})" for m in missing]
    if resolver.notes:
        lines += ["", "## Notes"] + resolver.notes
    if clashes:
        lines += ["", "## Declared incompatibilities"]
        for a, b in clashes:
            lines.append(f"- {resolver.by_project[a]['title']} says it is incompatible with {resolver.by_project[b]['title']}")
    report = "\n".join(lines) + "\n"
    with open(os.path.join(args.out, "report.md"), "w") as f:
        f.write(report)
    print(report)
    print(f"Wrote {pack_path} with {len(files)} mods + Hollow Hours Core")
    if clashes:
        print("Incompatible mods selected", file=sys.stderr)
        sys.exit(2)


if __name__ == "__main__":
    main()
