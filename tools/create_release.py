#!/usr/bin/env python3
"""Validate APKs, upload them to a draft, then publish a verified release."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess

ROOT = Path(__file__).resolve().parents[1]
REPO = "MTH-96/ClockSeconds-Fork"
EXPECTED_FINGERPRINT = os.environ.get(
    "RELEASE_EXPECTED_FINGERPRINT",
    "a3725eddaef0c360134548a8e8afb442c70db5f6ddfe5aab44bf09c1b3b23f22",
).lower().replace(":", "")
PACKAGES = {
    "io.github.kelebao.colorosclockseconds": "",
    "io.github.kelebao.colorosclockseconds.modern": "-api102",
}


def run(*cmd, allow_failure=False):
    result = subprocess.run(cmd, capture_output=True, encoding="utf-8", errors="replace")
    if result.returncode and not allow_failure:
        raise SystemExit(result.stderr.strip() or result.stdout.strip() or f"{cmd[0]} failed")
    return None if result.returncode else result.stdout.strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--tag", required=True)
    parser.add_argument("--title")
    parser.add_argument("--apk", action="append", type=Path, required=True)
    parser.add_argument("--body", type=Path, required=True)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--confirm", action="store_true")
    mode.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
    version_code = re.search(r'versionCode\s*=\s*(\d+)', gradle)[1]
    version = re.search(r'versionName\s*=\s*"([^"]+)"', gradle)[1]
    if args.tag != f"v{version}" or not args.body.is_file():
        parser.error(f"Expected tag v{version} and a valid Markdown release body")
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk:
        parser.error("Set ANDROID_HOME to locate Android build tools")
    tool_names = ("aapt2.exe", "apksigner.bat") if os.name == "nt" else ("aapt2", "apksigner")
    tools = next((path for path in sorted((Path(sdk) / "build-tools").iterdir(), reverse=True)
                  if all((path / tool).is_file() for tool in tool_names)), None)
    if not tools:
        parser.error("Could not locate aapt2 and apksigner")
    aapt, apksigner = [str(tools / tool) for tool in tool_names]

    packages = set()
    digests = {}
    for apk in args.apk:
        if not apk.is_file() or apk.name in digests:
            parser.error(f"Missing APK or duplicate filename: {apk}")
        metadata = run(aapt, "dump", "badging", str(apk))
        identity = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'",
                             metadata, flags=re.M)
        if not identity:
            parser.error(f"No package metadata found in {apk.name}")
        package, code, name = identity.groups()
        if package not in PACKAGES or package in packages or code != version_code or name != version + PACKAGES[package]:
            parser.error(f"Unexpected package or version in {apk.name}: {package} {code}/{name}")
        certs = run(apksigner, "verify", "--print-certs", str(apk))
        fingerprint = re.search(r"certificate SHA-256 digest: ([0-9a-fA-F]+)", certs)
        if not fingerprint or fingerprint[1].lower() != EXPECTED_FINGERPRINT:
            parser.error(f"Unexpected signing certificate in {apk.name}")
        packages.add(package)
        digests[apk.name] = "sha256:" + hashlib.sha256(apk.read_bytes()).hexdigest()
        print(f"Verified {apk.name}: {package} {code}/{name}")
    if packages != PACKAGES.keys():
        parser.error("Provide the signed Legacy and API 102 release APKs")
    if args.dry_run:
        return

    if run("gh", "repo", "view", REPO, "--json", "visibility", "--jq", ".visibility") != "PUBLIC":
        parser.error(f"Expected {REPO} to be public")

    def release():
        data = run("gh", "release", "view", args.tag, "--repo", REPO,
                   "--json", "assets,isDraft,url", allow_failure=True)
        return json.loads(data) if data else None

    info = release()
    if info is None:
        run("gh", "release", "create", args.tag, "--repo", REPO, "--verify-tag", "--draft",
            "--title", args.title or args.tag, "--notes-file", str(args.body))
        info = release()
    if info is None:
        parser.error("GitHub did not return the draft release")

    def remote_digests(entry):
        return {asset["name"]: asset.get("digest") for asset in entry["assets"]}

    if info["isDraft"]:
        uploaded = remote_digests(info)
        for apk in args.apk:
            if apk.name not in uploaded:
                run("gh", "release", "upload", args.tag, str(apk), "--repo", REPO)
        info = release()
        if info is None or remote_digests(info) != digests:
            parser.error("The draft assets do not match the signed local APKs")
        run("gh", "release", "edit", args.tag, "--repo", REPO, "--draft=false", "--latest")
        info = release()
    if info is None or info["isDraft"] or remote_digests(info) != digests:
        parser.error(f"Could not verify published release {args.tag}")
    print(info["url"])


if __name__ == "__main__":
    main()
