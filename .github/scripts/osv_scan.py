#!/usr/bin/env python3
# Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
"""Checks every library in Pocket Box's Gradle lock files against the OSV advisory database (osv.dev).

Fails (exit 1) on any High or Critical advisory, on an advisory whose severity isn't given, and on any
failed lookup. Lower severities are printed as warnings. Sends only library names and versions.
Usage: python3 .github/scripts/osv_scan.py [android-dir]   (standard library only, no packages)
"""
import glob
import json
import os
import sys
import urllib.request

API = "https://api.osv.dev/v1"
BLOCKING = {"HIGH", "CRITICAL"}


def post(path, body):
    request = urllib.request.Request(f"{API}/{path}", data=json.dumps(body).encode(), headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=60) as response:
        return json.load(response)


def get(path):
    with urllib.request.urlopen(f"{API}/{path}", timeout=60) as response:
        return json.load(response)


def locked_libraries(root):
    libraries = set()
    for path in glob.glob(os.path.join(root, "**", "*.lockfile"), recursive=True):
        with open(path, encoding="utf-8") as lockfile:
            for line in lockfile:
                line = line.strip()
                if line and not line.startswith("#") and not line.startswith("empty="):
                    libraries.add(line.split("=", 1)[0])
    return sorted(libraries)


def severity(advisory):
    level = (advisory.get("database_specific") or {}).get("severity")
    return level.upper() if isinstance(level, str) else "UNKNOWN"


def main():
    root = sys.argv[1] if len(sys.argv) > 1 else "android"
    libraries = locked_libraries(root)
    if not libraries:
        print("::error::No Gradle lock files found under " + root)
        return 1
    found, failed = {}, 0
    for start in range(0, len(libraries), 500):
        chunk = libraries[start:start + 500]
        queries = [{"package": {"ecosystem": "Maven", "name": ":".join(lib.split(":")[:2])}, "version": lib.split(":")[2]} for lib in chunk]
        try:
            results = post("querybatch", {"queries": queries})["results"]
        except Exception as error:  # noqa: BLE001 - any failure must fail the scan
            print(f"::error::OSV lookup failed: {error}")
            failed += 1
            continue
        for library, query, result in zip(chunk, queries, results):
            ids = [v["id"] for v in result.get("vulns", [])]
            token = result.get("next_page_token")
            while token:  # more advisories than fit in one answer: fetch the rest
                try:
                    page = post("query", dict(query, page_token=token))
                except Exception as error:  # noqa: BLE001
                    print(f"::error::OSV lookup failed for {library}: {error}")
                    failed += 1
                    break
                ids += [v["id"] for v in page.get("vulns", [])]
                token = page.get("next_page_token")
            if ids:
                found[library] = ids
    blocking = 0
    for library, ids in found.items():
        for advisory_id in ids:
            try:
                level = severity(get(f"vulns/{advisory_id}"))
            except Exception as error:  # noqa: BLE001
                print(f"::error::Couldn't read {advisory_id}: {error}")
                failed += 1
                continue
            kind = "error" if level in BLOCKING or level == "UNKNOWN" else "warning"
            blocking += kind == "error"
            print(f"::{kind}::{library}: {advisory_id} ({level}) https://osv.dev/vulnerability/{advisory_id}")
    print(f"Checked {len(libraries)} library versions: {len(found)} with advisories, {blocking} blocking, {failed} failed lookups.")
    return 1 if blocking or failed else 0


if __name__ == "__main__":
    sys.exit(main())
