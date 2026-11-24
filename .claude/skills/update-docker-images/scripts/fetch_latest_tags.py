#!/usr/bin/env python3
"""
Report the latest stable tag of every IMAGE_* variable in collections/.env.

The image behind each variable is discovered from the compose files and the
Containerfiles of the repository (``image: <repo>:${IMAGE_X}`` and
``FROM <repo>:${IMAGE_X}``). Tags are read from the registry API
(``/v2/<repo>/tags/list``), which returns the complete tag list, so stable
releases are never hidden behind nightly or per-architecture tags.

A candidate tag must:
  - be purely numeric (``18.7``, ``v3.16.0``): no rc/beta/alpine/arch suffixes;
  - use the same ``v`` prefix and the same number of components as the current
    pin, so ``26.8.2`` is chosen over the floating ``26.8``;
  - keep the current major for the variables in MAJOR_LOCKED.

Usage (from the repository root):
    python3 .claude/skills/update-docker-images/scripts/fetch_latest_tags.py [path/to/.env]

Exit code: 0 when every image was resolved, 1 when at least one was skipped,
2 when the .env file cannot be read.
"""

import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from typing import Dict, List, Optional, Set, Tuple

ENV_FILE = sys.argv[1] if len(sys.argv) > 1 else "collections/.env"

# Variables that may only move within their current major version.
# IMAGE_JRE is tied to the Java version of the application (Java 25).
MAJOR_LOCKED = {"IMAGE_JRE"}

TIMEOUT_SECONDS = 30
MAX_PAGES = 200
SKIP_DIRS = {".git", ".idea", ".venv", ".vscode", "bin", "logs", "node_modules", "target"}

IMAGE_REF_RE = re.compile(r"""(?:image:|FROM)\s+["']?([^\s"'$:]+):\$\{(IMAGE_[A-Z0-9_]+)\}""")
NUMERIC_TAG_RE = re.compile(r"^v?\d+(\.\d+)*$")
BEARER_PARAM_RE = re.compile(r'(\w+)="([^"]*)"')
LINK_NEXT_RE = re.compile(r'<([^>]+)>\s*;\s*rel="next"')


def read_env(path: str) -> Dict[str, str]:
    pins: Dict[str, str] = {}
    with open(path, encoding="utf-8") as f:
        for line in f:
            line = line.strip()
            if line.startswith("IMAGE_") and "=" in line:
                key, value = line.split("=", 1)
                pins[key.strip()] = value.strip().strip("\"'")
    return pins


def discover_images(root: str) -> Dict[str, Set[str]]:
    """Map each IMAGE_* variable to the image repositories that use it."""
    images: Dict[str, Set[str]] = {}
    for dirpath, dirnames, filenames in os.walk(root):
        dirnames[:] = [d for d in dirnames if d not in SKIP_DIRS]
        for name in filenames:
            lower = name.lower()
            is_compose = "compose" in lower and lower.endswith((".yaml", ".yml"))
            is_build = lower.startswith(("containerfile", "dockerfile"))
            if not (is_compose or is_build):
                continue
            with open(os.path.join(dirpath, name), encoding="utf-8") as f:
                for repo, var in IMAGE_REF_RE.findall(f.read()):
                    images.setdefault(var, set()).add(repo)
    return images


def registry_and_path(repo: str) -> Tuple[str, str]:
    """Split an image reference into the registry API host and the repository path."""
    first, _, rest = repo.partition("/")
    if rest and ("." in first or first == "localhost"):
        host, path = first, rest
    else:
        host, path = "docker.io", repo
    if host == "docker.io":
        host = "registry-1.docker.io"
        if "/" not in path:
            path = "library/" + path
    return host, path


def open_url(url: str, token: Optional[str] = None):
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    request = urllib.request.Request(url, headers=headers)
    return urllib.request.urlopen(request, timeout=TIMEOUT_SECONDS)


def fetch_token(challenge: str) -> str:
    """Get an anonymous pull token from a ``Bearer realm=...`` challenge."""
    params = dict(BEARER_PARAM_RE.findall(challenge))
    realm = params.pop("realm", None)
    if not challenge.lower().startswith("bearer") or not realm:
        raise RuntimeError("unsupported auth challenge: " + challenge)
    with open_url(realm + "?" + urllib.parse.urlencode(params)) as response:
        data = json.loads(response.read())
    return data.get("token") or data["access_token"]


def fetch_tags(repo: str) -> List[str]:
    """Read every tag of the repository, following the registry pagination."""
    host, path = registry_and_path(repo)
    base = "https://" + host
    url = base + "/v2/" + path + "/tags/list"
    token: Optional[str] = None
    tags: List[str] = []
    for _ in range(MAX_PAGES):
        try:
            response = open_url(url, token)
        except urllib.error.HTTPError as error:
            challenge = error.headers.get("WWW-Authenticate", "")
            if error.code != 401 or token is not None or not challenge:
                raise
            token = fetch_token(challenge)
            continue
        with response:
            tags.extend(json.loads(response.read()).get("tags") or [])
            link = response.headers.get("Link", "")
        match = LINK_NEXT_RE.search(link)
        if not match:
            return tags
        url = urllib.parse.urljoin(base, match.group(1))
    raise RuntimeError("more than %d pages of tags" % MAX_PAGES)


def version(tag: str) -> Tuple[int, ...]:
    return tuple(int(part) for part in tag.lstrip("v").split("."))


def best_tag(tags: List[str], current: str, lock_major: bool) -> Optional[str]:
    """Highest numeric tag in the same format as the current pin."""
    has_v = current.startswith("v")
    size = len(version(current))
    major = version(current)[0]
    candidates = [
        tag
        for tag in tags
        if NUMERIC_TAG_RE.match(tag)
        and tag.startswith("v") == has_v
        and len(version(tag)) == size
        and (not lock_major or version(tag)[0] == major)
    ]
    return max(candidates, key=version, default=None)


def describe(error: Exception) -> str:
    if isinstance(error, urllib.error.HTTPError):
        return "HTTP %d" % error.code
    if isinstance(error, urllib.error.URLError):
        return str(error.reason)
    return str(error) or type(error).__name__


def resolve(var: str, current: str, repos: Set[str]) -> Tuple[str, str]:
    """Return (latest tag, status) for one variable."""
    if not repos:
        return current, "skipped: not used by any compose file or Containerfile"
    if len(repos) > 1:
        return current, "skipped: used with different images"
    if not NUMERIC_TAG_RE.match(current):
        return current, "skipped: current pin is not a numeric version"
    try:
        tags = fetch_tags(next(iter(repos)))
    except (OSError, ValueError, KeyError, RuntimeError) as error:
        return current, "skipped: " + describe(error)
    best = best_tag(tags, current, var in MAJOR_LOCKED)
    if best is None:
        return current, "skipped: no stable tag in the same format as the current pin"
    if version(best) > version(current):
        is_major = version(best)[0] > version(current)[0]
        return best, "updated (major)" if is_major else "updated"
    if current not in tags:
        return current, "skipped: current tag not found in the registry"
    return current, "unchanged"


def main() -> int:
    try:
        pins = read_env(ENV_FILE)
    except OSError as error:
        print("Cannot read %s: %s" % (ENV_FILE, error), file=sys.stderr)
        return 2
    images = discover_images(".")

    rows = []
    for var, current in pins.items():
        repos = images.get(var, set())
        latest, status = resolve(var, current, repos)
        rows.append((var, ", ".join(sorted(repos)) or "?", current, latest, status))

    header = ("Variable", "Image", "Current", "Latest")
    widths = [max(len(row[i]) for row in rows + [header + ("",)]) for i in range(4)]
    line = "  ".join("%-" + str(w) + "s" for w in widths) + "  %s"
    print(line % (header + ("Status",)))
    print("-" * (sum(widths) + 2 * len(widths) + 16))
    for var, repo, current, latest, status in rows:
        icon = "✓" if status.startswith("updated") else "⚠" if status.startswith("skipped") else "—"
        print(line % (var, repo, current, latest, icon + " " + status))

    print("\n--- UPDATES ---")
    for var, _, _, latest, status in rows:
        if status.startswith("updated"):
            print("UPDATE:%s=%s" % (var, latest))

    return 1 if any(row[4].startswith("skipped") for row in rows) else 0


if __name__ == "__main__":
    sys.exit(main())
