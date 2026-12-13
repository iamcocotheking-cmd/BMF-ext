#!/usr/bin/env python3
"""Downloads the Flashback jar needed to compile, from Modrinth's public API, into libs/."""
import hashlib
import json
import pathlib
import re
import urllib.parse
import urllib.request

VERSION = "0.39.10"
MINECRAFT = "1.21.11"
HEADERS = {"User-Agent": "flashback-animator-build/1.0"}


def get(url):
    return urllib.request.urlopen(urllib.request.Request(url, headers=HEADERS), timeout=60).read()


query = urllib.parse.urlencode({"game_versions": json.dumps([MINECRAFT]), "loaders": json.dumps(["fabric"])})
versions = json.loads(get(f"https://api.modrinth.com/v2/project/flashback/version?{query}"))
pattern = re.compile(r"(?<![\d.])" + re.escape(VERSION) + r"(?![\d.])")
matches = [v for v in versions if pattern.search(v["version_number"])]
if not matches:
    raise SystemExit(f"Flashback {VERSION} for {MINECRAFT} not found. Available: "
                     + ", ".join(v["version_number"] for v in versions))
files = matches[0]["files"]
chosen = next((f for f in files if f.get("primary")), files[0])
data = get(chosen["url"])
if hashlib.sha512(data).hexdigest() != chosen["hashes"]["sha512"]:
    raise SystemExit("Checksum mismatch, not saving")
target = pathlib.Path(__file__).resolve().parent.parent / "libs" / f"flashback-{VERSION}.jar"
target.parent.mkdir(exist_ok=True)
target.write_bytes(data)
print(f"Saved {target}")
