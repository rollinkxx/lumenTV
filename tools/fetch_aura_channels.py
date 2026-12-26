#!/usr/bin/env python3
"""Download the public Aura TV channel list and keep a checked copy in the repo.

The Aura TV app (``com.luthpunk.aurastream``) publishes only its channel list and
EPG ids at ``epg_channels.json``. Its stream endpoint needs a device id and
answers 401, so LumenTV keeps its own probed streams and uses this file only for
the channel names, the EPG ids and the five groups.

The saved payload is validated so a changed upstream shape fails loudly instead
of producing an empty or half-broken list. A ``.sha256`` file next to the JSON
records the exact bytes that were accepted.

Usage:
    python3 tools/fetch_aura_channels.py
    python3 tools/fetch_aura_channels.py --check
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import sys
import time
import urllib.error
import urllib.request
from typing import Any

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
AURA_URL = "https://raw.githubusercontent.com/luthpunk/aura-tv-assets/main/epg_channels.json"
AURA_DATA_DIR = os.path.join(ROOT, "tools", "data")
JSON_NAME = "aura_channels.json"
SHA_NAME = "aura_channels.sha256"
AURA_GROUPS = ("SPORTS", "MOVIES", "MALAYSIA", "KIDS", "INDONESIA")
REQUIRED_FIELDS = ("name", "tvg_id", "group")
# ``tvg_id`` is empty for 89 of the 323 entries upstream, so only its presence
# is required; name and group must carry text.
NON_EMPTY_FIELDS = ("name", "group")
USER_AGENT = "LumenTV-Catalog/2.3 (+https://github.com/rollinkxx/lumenTV)"


class AuraPayloadError(ValueError):
    """The downloaded payload does not have the shape the catalog needs."""


def validate_payload(payload: Any) -> list[dict[str, str]]:
    """Return the normalized channel entries or raise ``AuraPayloadError``."""
    if not isinstance(payload, dict):
        raise AuraPayloadError(f"payload bukan objek JSON: {type(payload).__name__}")
    channels = payload.get("channels")
    if not isinstance(channels, list):
        raise AuraPayloadError("payload tidak memuat daftar 'channels'")
    if not channels:
        raise AuraPayloadError("daftar 'channels' kosong")

    normalized: list[dict[str, str]] = []
    for index, entry in enumerate(channels):
        if not isinstance(entry, dict):
            raise AuraPayloadError(f"channel #{index} bukan objek JSON")
        missing = [field for field in REQUIRED_FIELDS if field not in entry]
        if missing:
            raise AuraPayloadError(f"channel #{index} tanpa field {missing}")
        empty = [field for field in NON_EMPTY_FIELDS if not str(entry.get(field) or "").strip()]
        if empty:
            raise AuraPayloadError(f"channel #{index} memakai field kosong {empty}")
        group = str(entry["group"]).strip().upper()
        if group not in AURA_GROUPS:
            raise AuraPayloadError(f"channel #{index} memakai grup tak dikenal: {group}")
        normalized.append(
            {
                "name": str(entry["name"]).strip(),
                "tvg_id": str(entry.get("tvg_id") or "").strip(),
                "group": group,
            }
        )
    return normalized


def parse_payload(raw: bytes) -> list[dict[str, str]]:
    try:
        payload = json.loads(raw.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as error:
        raise AuraPayloadError(f"payload bukan JSON yang valid: {error}") from error
    return validate_payload(payload)


def canonical_bytes(payload: Any) -> bytes:
    """Stable serialization: upstream order kept, keys sorted, two space indent.

    Re-running the importer with an unchanged upstream file therefore writes
    identical bytes and an unchanged digest.
    """
    channels = validate_payload(payload)
    return (
        json.dumps({"channels": channels}, ensure_ascii=False, indent=2, sort_keys=True) + "\n"
    ).encode("utf-8")


def download(url: str = AURA_URL, timeout: float = 30.0, retries: int = 3) -> bytes:
    last_error: Exception | None = None
    for attempt in range(1, retries + 1):
        request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                return response.read()
        except (urllib.error.URLError, TimeoutError, OSError) as error:
            last_error = error
            if attempt < retries:
                time.sleep(2 * attempt)
    raise SystemExit(f"gagal mengunduh {url}: {last_error}")


def write_payload(payload: Any, directory: str = AURA_DATA_DIR) -> str:
    """Write the channel list plus its digest line; return the digest."""
    data = canonical_bytes(payload)
    os.makedirs(directory, exist_ok=True)
    digest = hashlib.sha256(data).hexdigest()
    with open(os.path.join(directory, JSON_NAME), "wb") as handle:
        handle.write(data)
    with open(os.path.join(directory, SHA_NAME), "w", encoding="utf-8") as handle:
        handle.write(f"{digest}  {JSON_NAME}\n")
    return digest


def local_digest(directory: str = AURA_DATA_DIR) -> str | None:
    path = os.path.join(directory, JSON_NAME)
    if not os.path.exists(path):
        return None
    with open(path, "rb") as handle:
        return hashlib.sha256(handle.read()).hexdigest()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--url", default=AURA_URL)
    parser.add_argument("--output-dir", default=AURA_DATA_DIR)
    parser.add_argument(
        "--check",
        action="store_true",
        help="Only compare the saved list with upstream; exit 1 when it changed.",
    )
    args = parser.parse_args()

    channels = parse_payload(download(args.url))
    groups: dict[str, int] = {}
    for channel in channels:
        groups[channel["group"]] = groups.get(channel["group"], 0) + 1
    print(f"downloaded {len(channels)} channels: " + ", ".join(
        f"{group}={count}" for group, count in sorted(groups.items())
    ))

    previous = local_digest(args.output_dir)
    digest = write_payload({"channels": channels}, args.output_dir)
    print(f"wrote {os.path.join(args.output_dir, JSON_NAME)} sha256={digest}")

    if args.check and previous and previous != digest:
        print(f"daftar berubah: lokal {previous} != upstream {digest}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
