#!/usr/bin/env python3
"""Checks catalog/index.json: schema, fields, and that every zip downloads and matches its SHA-256.

Usage: python3 scripts/check_catalog.py [--offline] catalog/index.json
"""
import hashlib
import io
import json
import re
import sys
import urllib.request
import zipfile

ID_RE = re.compile(r"^[a-zA-Z][a-zA-Z0-9._-]+$")
SHA_RE = re.compile(r"^[0-9a-f]{64}$")
REQUIRED = ["id", "name", "version", "versionCode", "zipUrl", "sha256", "author", "license", "source"]
KNOWN_REQS = {"zygisk", "dvfel"}


def fail(errors, msg):
    errors.append(msg)
    print("ERROR:", msg)


def check(path, offline):
    errors = []
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    if data.get("schema") != 1:
        fail(errors, "schema must be 1")
    seen = set()
    for m in data.get("modules", []):
        mid = m.get("id", "?")
        for key in REQUIRED:
            if key not in m:
                fail(errors, f"{mid}: missing {key}")
        if not ID_RE.match(mid):
            fail(errors, f"{mid}: invalid id")
        if mid in seen:
            fail(errors, f"{mid}: duplicate id")
        seen.add(mid)
        if not SHA_RE.match(m.get("sha256", "")):
            fail(errors, f"{mid}: sha256 must be 64 lowercase hex characters")
        if not str(m.get("zipUrl", "")).startswith("https://"):
            fail(errors, f"{mid}: zipUrl must use https")
        if not isinstance(m.get("versionCode"), int) or m["versionCode"] <= 0:
            fail(errors, f"{mid}: versionCode must be a positive integer")
        for r in m.get("requires", []):
            if r not in KNOWN_REQS and not ID_RE.match(r):
                fail(errors, f"{mid}: unknown requirement {r}")
        for c in m.get("conflicts", []):
            if not ID_RE.match(c):
                fail(errors, f"{mid}: invalid conflict id {c}")
        name = m.get("name", {})
        if not name.get("en"):
            fail(errors, f"{mid}: name.en is required")
        if offline:
            continue
        print(f"Downloading {mid} ...")
        req = urllib.request.Request(m["zipUrl"], headers={"User-Agent": "cube3-catalog-check"})
        with urllib.request.urlopen(req, timeout=120) as resp:
            blob = resp.read()
        digest = hashlib.sha256(blob).hexdigest()
        if digest != m["sha256"]:
            fail(errors, f"{mid}: sha256 is {digest}, catalog says {m['sha256']}")
        if m.get("size") and m["size"] != len(blob):
            fail(errors, f"{mid}: size is {len(blob)}, catalog says {m['size']}")
        try:
            with zipfile.ZipFile(io.BytesIO(blob)) as z:
                props = dict(
                    line.split("=", 1)
                    for line in z.read("module.prop").decode("utf-8", "replace").splitlines()
                    if "=" in line and not line.startswith("#")
                )
        except (KeyError, zipfile.BadZipFile) as e:
            fail(errors, f"{mid}: cannot read module.prop from zip ({e})")
            continue
        if props.get("id", "").strip() != mid:
            fail(errors, f"{mid}: module.prop id is {props.get('id')}")
        if props.get("versionCode", "").strip() != str(m["versionCode"]):
            fail(errors, f"{mid}: module.prop versionCode is {props.get('versionCode')}, catalog says {m['versionCode']}")
    print(f"Checked {len(seen)} modules, {len(errors)} problem(s).")
    return 1 if errors else 0


if __name__ == "__main__":
    args = [a for a in sys.argv[1:] if a != "--offline"]
    sys.exit(check(args[0] if args else "catalog/index.json", "--offline" in sys.argv))
