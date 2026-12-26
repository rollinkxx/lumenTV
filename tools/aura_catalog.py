#!/usr/bin/env python3
"""Map the Aura TV channel list onto the probed LumenTV catalog.

The Aura list is the source of truth for which channels exist in 2.3.0 and for
the five top-level groups. Aura names are matched to catalog channels with the
shared ``normalize_channel_name`` key, so ``Cartoonito HD`` finds ``Cartoonito``
and ``GTV`` finds ``GTV``. A name that has no catalog twin is reported, never
invented.

Outputs:
    build/aura-mapping.json          matched/unmatched report per group
    build/aura-candidate.json.gz     catalog of matched channels, ready to probe

Usage:
    python3 tools/fetch_aura_channels.py
    python3 tools/aura_catalog.py
"""

from __future__ import annotations

import argparse
import hashlib
import json
import os
from collections import defaultdict
from datetime import datetime, timezone
from typing import Any

import fetch_aura_channels as fa
from fetch_channels import (
    compute_stats,
    dedupe_channels,
    load_catalog_payload,
    normalize_channel_name,
    write_catalog,
)

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_AURA = os.path.join(ROOT, "tools", "data", "aura_channels.json")
DEFAULT_CATALOG = os.path.join(ROOT, "app", "src", "main", "assets", "channels.json.gzip")
DEFAULT_REPORT = os.path.join(ROOT, "build", "aura-mapping.json")
DEFAULT_CANDIDATE = os.path.join(ROOT, "build", "aura-candidate.json.gz")

AURA_CATEGORIES = [
    ("aura-indonesia", "Indonesia"),
    ("aura-sports", "Sports"),
    ("aura-movies", "Movies"),
    ("aura-kids", "Kids"),
    ("aura-malaysia", "Malaysia"),
]
AURA_CATEGORY_NAMES = dict(AURA_CATEGORIES)
AURA_CATEGORY_ORDER = [identifier for identifier, _ in AURA_CATEGORIES]
GROUP_CATEGORY = {
    "INDONESIA": "aura-indonesia",
    "SPORTS": "aura-sports",
    "MOVIES": "aura-movies",
    "KIDS": "aura-kids",
    "MALAYSIA": "aura-malaysia",
}
# Groups named after a country prefer that country's feed when several catalog
# channels share the name.
GROUP_COUNTRIES = {"INDONESIA": "ID", "MALAYSIA": "MY"}

HEALTH_RANK = {"ok": 0, "geo": 1, "unknown": 2, "dead": 3}


def select_candidate(entry: dict[str, Any], candidates: list[dict[str, Any]]) -> dict[str, Any]:
    """Pick one catalog channel for an Aura name, deterministically.

    A country group wins over a healthier foreign name twin, because ``GTV`` in
    the INDONESIA group means the Indonesian GTV. Without a country match the
    healthiest channel wins, then the one with more feeds.
    """
    preferred = GROUP_COUNTRIES.get(str(entry.get("group") or ""))

    def sort_key(channel: dict[str, Any]) -> tuple:
        return (
            0 if preferred and channel.get("country") == preferred else 1,
            HEALTH_RANK.get(str(channel.get("health") or "unknown"), 2),
            -len(channel.get("streams") or []),
            str(channel.get("country") or ""),
            str(channel.get("id") or ""),
        )

    return sorted(candidates, key=sort_key)[0]


def match_aura_channels(
    aura_entries: list[dict[str, Any]],
    catalog_channels: list[dict[str, Any]],
) -> list[dict[str, Any]]:
    """Match every Aura name to at most one catalog channel."""
    by_key: dict[str, list[dict[str, Any]]] = defaultdict(list)
    for channel in catalog_channels:
        by_key[normalize_channel_name(channel.get("name"))].append(channel)

    records: list[dict[str, Any]] = []
    for entry in aura_entries:
        key = normalize_channel_name(entry.get("name"))
        candidates = by_key.get(key) or []
        record: dict[str, Any] = {
            "name": entry.get("name"),
            "tvgId": entry.get("tvg_id"),
            "group": entry.get("group"),
            "key": key,
            "candidateCount": len(candidates),
        }
        if candidates:
            chosen = select_candidate(entry, candidates)
            record.update(
                {
                    "status": "matched",
                    "channelId": chosen.get("id"),
                    "channelName": chosen.get("name"),
                    "country": chosen.get("country"),
                }
            )
        else:
            record.update({"status": "unmatched", "channelId": None})
        records.append(record)
    return records


def summarize(records: list[dict[str, Any]]) -> dict[str, Any]:
    by_group: dict[str, dict[str, int]] = {}
    unmatched: dict[str, list[str]] = {}
    keys: dict[str, int] = defaultdict(int)
    for record in records:
        group = str(record.get("group"))
        bucket = by_group.setdefault(group, {"total": 0, "matched": 0, "unmatched": 0})
        bucket["total"] += 1
        if record.get("status") == "matched":
            bucket["matched"] += 1
            keys[str(record.get("key"))] += 1
        else:
            bucket["unmatched"] += 1
            unmatched.setdefault(group, []).append(str(record.get("name")))
    duplicated = {key: count for key, count in keys.items() if count > 1}
    return {
        "totals": {
            "aura": len(records),
            "matched": sum(1 for record in records if record.get("status") == "matched"),
            "unmatched": sum(1 for record in records if record.get("status") != "matched"),
            "matchedKeys": len(keys),
            "duplicateKeys": sorted(duplicated),
        },
        "byGroup": {group: by_group[group] for group in sorted(by_group)},
        "unmatched": {
            group: sorted(names) for group, names in sorted(unmatched.items())
        },
    }


def _ordered_categories(categories: list[str]) -> list[str]:
    primary = [identifier for identifier in AURA_CATEGORY_ORDER if identifier in categories]
    secondary = [identifier for identifier in categories if identifier not in AURA_CATEGORY_ORDER]
    return primary + secondary


def build_candidate_catalog(
    records: list[dict[str, Any]],
    catalog_channels: list[dict[str, Any]],
    generated_at: str,
    max_streams: int = 3,
    source_categories: list[dict[str, Any]] | None = None,
    source_countries: list[dict[str, Any]] | None = None,
) -> dict[str, Any]:
    """Build the probe candidate: only matched Aura channels, Aura group first.

    Channels whose name is not in the Aura list are refused, so a catalog
    outside the curated list can never leak into the 2.3.0 asset.
    """
    by_id = {str(channel.get("id")): channel for channel in catalog_channels}
    entries: list[dict[str, Any]] = []
    for record in records:
        if record.get("status") != "matched":
            continue
        source = by_id.get(str(record.get("channelId")))
        if source is None:
            continue
        primary = GROUP_CATEGORY[str(record.get("group"))]
        categories = [primary]
        for category in source.get("categories") or []:
            if category not in categories:
                categories.append(category)
        streams = []
        for stream in source.get("streams") or []:
            clean = {key: value for key, value in stream.items()
                     if key not in ("health", "latencyMs", "verifiedAt")}
            streams.append(clean)
        entry: dict[str, Any] = {
            "id": source.get("id"),
            "name": source.get("name"),
            "country": source.get("country"),
            "countryName": source.get("countryName"),
            "language": source.get("language"),
            "languageName": source.get("languageName"),
            "categories": categories,
            "logo": source.get("logo"),
            "source": source.get("source"),
            "health": "unknown",
            "streams": streams,
        }
        legacy = sorted({
            str(source.get("id")),
            *(str(value) for value in source.get("legacyIds") or []),
        })
        entry["legacyIds"] = legacy
        entries.append(entry)

    merged, _ = dedupe_channels(entries, max_streams=max_streams)
    for channel in merged:
        channel["categories"] = _ordered_categories(list(channel.get("categories") or []))
    merged.sort(key=lambda channel: (str(channel.get("name") or "").casefold(), str(channel["id"])))

    categories = [{"id": identifier, "name": name} for identifier, name in AURA_CATEGORIES]
    known = {item["id"] for item in categories}
    for item in source_categories or []:
        if str(item.get("id")) in known:
            continue
        categories.append({"id": str(item["id"]), "name": str(item.get("name") or item["id"])})
        known.add(str(item["id"]))

    stats = compute_stats(merged, categories, list(source_countries or []))
    return {
        "version": 1,
        "generatedAt": generated_at,
        "stats": stats,
        "channels": merged,
    }


def write_outputs(
    aura_entries: list[dict[str, Any]],
    catalog_channels: list[dict[str, Any]],
    report_path: str,
    candidate_path: str,
    generated_at: str,
    max_streams: int = 3,
    source_categories: list[dict[str, Any]] | None = None,
    source_countries: list[dict[str, Any]] | None = None,
    source_url: str = fa.AURA_URL,
) -> dict[str, Any]:
    records = match_aura_channels(aura_entries, catalog_channels)
    summary = summarize(records)
    candidate = build_candidate_catalog(
        records,
        catalog_channels,
        generated_at=generated_at,
        max_streams=max_streams,
        source_categories=source_categories,
        source_countries=source_countries,
    )

    report = {
        "generatedAt": generated_at,
        "source": {
            "url": source_url,
            "sha256": hashlib.sha256(
                fa.canonical_bytes({"channels": aura_entries})
            ).hexdigest(),
            "channels": len(aura_entries),
        },
        **summary,
        "matches": records,
    }
    os.makedirs(os.path.dirname(os.path.abspath(report_path)), exist_ok=True)
    with open(report_path, "w", encoding="utf-8") as handle:
        json.dump(report, handle, ensure_ascii=False, indent=1)
        handle.write("\n")
    payload = json.dumps(candidate, ensure_ascii=False, separators=(",", ":")) + "\n"
    write_catalog(candidate_path, payload)
    return summary


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--aura", default=DEFAULT_AURA)
    parser.add_argument("--catalog", default=DEFAULT_CATALOG)
    parser.add_argument("--report", default=DEFAULT_REPORT)
    parser.add_argument("--candidate", default=DEFAULT_CANDIDATE)
    parser.add_argument("--max-streams", type=int, default=3)
    parser.add_argument("--generated-at", default="")
    args = parser.parse_args()

    with open(args.aura, encoding="utf-8") as handle:
        aura_entries = fa.validate_payload(json.load(handle))
    catalog = load_catalog_payload(args.catalog)
    generated_at = args.generated_at or datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")

    summary = write_outputs(
        aura_entries,
        catalog["channels"],
        report_path=args.report,
        candidate_path=args.candidate,
        generated_at=generated_at,
        max_streams=args.max_streams,
        source_categories=(catalog.get("stats") or {}).get("categories") or [],
        source_countries=(catalog.get("stats") or {}).get("countries") or [],
    )

    totals = summary["totals"]
    print(
        f"aura={totals['aura']} matched={totals['matched']} unmatched={totals['unmatched']} "
        f"uniqueMatched={totals['matchedKeys']} duplicateKeys={totals['duplicateKeys']}"
    )
    for group, item in summary["byGroup"].items():
        print(
            f"  {group:<10} total={item['total']:<4} matched={item['matched']:<4} "
            f"unmatched={item['unmatched']}"
        )
    print(f"wrote {args.report}")
    print(f"wrote {args.candidate}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
