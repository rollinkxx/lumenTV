#!/usr/bin/env python3
"""Build the LumenTV channel catalog from the public iptv-org API.

The output is written to app/src/main/assets/channels.json in a compact,
stable order so that re-running the script against the same API snapshot
produces a minimal diff.

Usage:
    python3 tools/fetch_channels.py
    python3 tools/fetch_channels.py --generated-at 2026-01-01
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from typing import Any, Iterable

API_BASE = "https://iptv-org.github.io/api"
DEFAULT_OUTPUT = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    "app",
    "src",
    "main",
    "assets",
    "channels.json",
)

# Only these container formats are supported by the v1 player.
VALID_SUFFIXES = (".m3u8", ".mpd", ".ts")
LOGO_FORMATS = ("PNG", "JPEG", "WEBP")

CATEGORY_NAMES_ID = {
    "animation": "Animasi",
    "auto": "Otomotif",
    "business": "Bisnis",
    "classic": "Klasik",
    "comedy": "Komedi",
    "cooking": "Kuliner",
    "culture": "Budaya",
    "documentary": "Dokumenter",
    "education": "Pendidikan",
    "entertainment": "Hiburan",
    "family": "Keluarga",
    "general": "Umum",
    "interactive": "Interaktif",
    "kids": "Anak",
    "legislative": "Legislatif",
    "lifestyle": "Gaya Hidup",
    "movies": "Film",
    "music": "Musik",
    "news": "Berita",
    "outdoor": "Luar Ruang",
    "public": "Publik",
    "relax": "Relaksasi",
    "religious": "Keagamaan",
    "science": "Sains",
    "series": "Serial",
    "shop": "Belanja",
    "sports": "Olahraga",
    "travel": "Perjalanan",
    "weather": "Cuaca",
}

# Indonesian labels for the countries with the largest catalogs.
# Countries outside this map keep the iptv-org (English) name.
COUNTRY_NAMES_ID = {
    "AR": "Argentina", "AT": "Austria", "AU": "Australia", "BE": "Belgia",
    "BG": "Bulgaria", "BO": "Bolivia", "BR": "Brasil", "CA": "Kanada",
    "CH": "Swiss", "CL": "Chili", "CN": "Tiongkok", "CO": "Kolombia",
    "CZ": "Ceko", "DE": "Jerman", "DK": "Denmark", "DO": "Republik Dominika",
    "EC": "Ekuador", "EE": "Estonia", "EG": "Mesir", "ES": "Spanyol",
    "FI": "Finlandia", "FR": "Prancis", "GB": "Inggris", "GR": "Yunani",
    "HK": "Hong Kong", "HR": "Kroasia", "HU": "Hungaria", "ID": "Indonesia",
    "IE": "Irlandia", "IL": "Israel", "IN": "India", "IQ": "Irak",
    "IR": "Iran", "IS": "Islandia", "IT": "Italia", "JP": "Jepang",
    "KR": "Korea Selatan", "LT": "Lituania", "LU": "Luksemburg", "LV": "Latvia",
    "MA": "Maroko", "MX": "Meksiko", "MY": "Malaysia", "NG": "Nigeria",
    "NL": "Belanda", "NO": "Norwegia", "NZ": "Selandia Baru", "PE": "Peru",
    "PH": "Filipina", "PK": "Pakistan", "PL": "Polandia", "PT": "Portugal",
    "PY": "Paraguay", "QA": "Qatar", "RO": "Rumania", "RS": "Serbia",
    "RU": "Rusia", "SA": "Arab Saudi", "SE": "Swedia", "SG": "Singapura",
    "SK": "Slowakia", "TH": "Thailand", "TR": "Turki", "TW": "Taiwan",
    "UA": "Ukraina", "US": "Amerika Serikat", "UY": "Uruguay", "VE": "Venezuela",
    "VN": "Vietnam", "ZA": "Afrika Selatan",
}


def fetch_json(url: str, timeout: int, retries: int = 3) -> Any:
    last_error: Exception | None = None
    for attempt in range(1, retries + 1):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "lumentv-catalog/1.0"})
            with urllib.request.urlopen(request, timeout=timeout) as response:
                return json.load(response)
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as exc:
            last_error = exc
            if attempt < retries:
                time.sleep(attempt * 2)
    raise RuntimeError(f"failed to download {url}: {last_error}")


def is_valid_stream_url(url: str) -> bool:
    try:
        parsed = urllib.parse.urlparse(url)
    except ValueError:
        return False
    if parsed.scheme not in ("http", "https") or not parsed.netloc:
        return False
    return parsed.path.lower().endswith(VALID_SUFFIXES)


def quality_rank(quality: str | None) -> int:
    if not quality:
        return 0
    digits = "".join(ch for ch in quality if ch.isdigit())
    return int(digits) if digits else 0


def best_logo(entries: Iterable[dict[str, Any]]) -> str | None:
    candidates = [
        entry
        for entry in entries
        if entry.get("in_use", True)
        and str(entry.get("format", "")).upper() in LOGO_FORMATS
        and entry.get("url")
    ]
    if not candidates:
        return None
    candidates.sort(
        key=lambda e: (
            -int(e.get("width") or 0),
            -int(e.get("height") or 0),
            str(e.get("url")),
        )
    )
    return str(candidates[0]["url"])


def primary_languages(feeds: list[dict[str, Any]]) -> dict[str, str]:
    """Map channel id -> primary language code, using the main feed when present."""
    result: dict[str, str] = {}
    ordered = sorted(feeds, key=lambda f: (not f.get("is_main", False), str(f.get("id") or "")))
    for feed in ordered:
        channel = feed.get("channel")
        languages = feed.get("languages") or []
        if channel and languages and str(channel) not in result:
            result[str(channel)] = str(languages[0])
    return result


def build_catalog(
    channels: list[dict[str, Any]],
    streams: list[dict[str, Any]],
    categories: list[dict[str, Any]],
    countries: list[dict[str, Any]],
    logos: list[dict[str, Any]],
    feeds: list[dict[str, Any]],
    languages: list[dict[str, Any]],
    max_streams: int,
) -> dict[str, Any]:
    language_names = {str(item["code"]): str(item["name"]) for item in languages}
    country_by_code = {str(c["code"]): c for c in countries}

    streams_by_channel: dict[str, list[dict[str, Any]]] = {}
    seen_urls: set[tuple[str, str]] = set()
    for stream in streams:
        channel_id = stream.get("channel")
        url = stream.get("url")
        if not channel_id or not isinstance(url, str) or not is_valid_stream_url(url):
            continue
        key = (str(channel_id), url)
        if key in seen_urls:
            continue
        seen_urls.add(key)
        streams_by_channel.setdefault(str(channel_id), []).append(stream)

    logos_by_channel: dict[str, list[dict[str, Any]]] = {}
    for logo in logos:
        channel_id = logo.get("channel")
        if channel_id:
            logos_by_channel.setdefault(str(channel_id), []).append(logo)

    feed_language = primary_languages(feeds)

    valid_categories = {str(c["id"]) for c in categories}
    category_order = {str(c["id"]): index for index, c in enumerate(categories)}

    catalog_channels: list[dict[str, Any]] = []
    category_counts: dict[str, int] = {}
    country_counts: dict[str, int] = {}
    stream_total = 0

    ordered_channels = sorted(
        channels,
        key=lambda c: (str(c.get("name") or "").casefold(), str(c.get("id"))),
    )
    for channel in ordered_channels:
        if channel.get("is_nsfw") or channel.get("closed"):
            continue
        channel_id = str(channel.get("id"))
        channel_streams = streams_by_channel.get(channel_id)
        if not channel_streams:
            continue

        deduped: list[dict[str, Any]] = []
        for stream in sorted(
            channel_streams,
            key=lambda s: (-quality_rank(s.get("quality")), str(s.get("url"))),
        ):
            if len(deduped) >= max_streams:
                break
            labels = [str(label) for label in (stream.get("labels") or [])]
            label = str(stream.get("title") or "").strip()
            if labels:
                label = f"{label} ({', '.join(labels)})" if label else ", ".join(labels)
            entry: dict[str, Any] = {"url": str(stream["url"])}
            if stream.get("quality"):
                entry["quality"] = str(stream["quality"])
            if label:
                entry["label"] = label
            if stream.get("user_agent"):
                entry["userAgent"] = str(stream["user_agent"])
            if stream.get("referrer"):
                entry["referrer"] = str(stream["referrer"])
            deduped.append(entry)

        if not deduped:
            continue

        raw_categories = [
            str(category)
            for category in (channel.get("categories") or [])
            if str(category) in valid_categories
        ]
        raw_categories.sort(key=lambda c: (category_order.get(c, 999), c))
        if not raw_categories:
            raw_categories = ["other"]

        country_code = channel.get("country")
        country = country_by_code.get(str(country_code)) if country_code else None
        country_name = None
        language_code = None
        if country:
            country_name = COUNTRY_NAMES_ID.get(str(country["code"]), str(country["name"]))
            country_languages = [str(code) for code in (country.get("languages") or [])]
            language_code = feed_language.get(channel_id) or (
                country_languages[0] if country_languages else None
            )
        else:
            language_code = feed_language.get(channel_id)

        entry: dict[str, Any] = {
            "id": channel_id,
            "name": str(channel.get("name") or channel_id),
            "country": str(country_code) if country_code else None,
            "countryName": country_name,
            "language": language_code,
            "languageName": language_names.get(language_code) if language_code else None,
            "categories": raw_categories,
            "logo": best_logo(logos_by_channel.get(channel_id, [])),
            "streams": deduped,
        }
        alt_names = [
            str(name)
            for name in (channel.get("alt_names") or [])
            if str(name).strip() and str(name) != entry["name"]
        ]
        if alt_names:
            entry["altNames"] = sorted(set(alt_names))

        catalog_channels.append(entry)
        stream_total += len(deduped)
        for category in raw_categories:
            category_counts[category] = category_counts.get(category, 0) + 1
        if country_code:
            key = str(country_code)
            country_counts[key] = country_counts.get(key, 0) + 1

    category_names = {
        str(c["id"]): CATEGORY_NAMES_ID.get(str(c["id"]), str(c["name"])) for c in categories
    }
    category_names["other"] = "Lainnya"
    category_index = {
        **{str(c["id"]): index for index, c in enumerate(categories)},
        "other": len(categories),
    }

    category_summary = [
        {"id": cid, "name": category_names[cid], "count": count}
        for cid, count in sorted(
            category_counts.items(),
            key=lambda item: (-item[1], category_index.get(item[0], 999), item[0]),
        )
    ]

    country_summary = [
        {
            "code": code,
            "name": COUNTRY_NAMES_ID.get(code, str(country_by_code[code]["name"])),
            "count": count,
        }
        for code, count in country_counts.items()
        if code in country_by_code
    ]
    country_summary.sort(key=lambda item: (-item["count"], item["name"].casefold(), item["code"]))

    return {
        "version": 1,
        "generatedAt": "",
        "stats": {
            "channelCount": len(catalog_channels),
            "streamCount": stream_total,
            "categories": category_summary,
            "countries": country_summary,
        },
        "channels": catalog_channels,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--api-base", default=API_BASE)
    parser.add_argument("--output", default=DEFAULT_OUTPUT)
    parser.add_argument("--max-streams", type=int, default=3)
    parser.add_argument("--timeout", type=int, default=60)
    parser.add_argument(
        "--generated-at",
        default=os.environ.get("SOURCE_DATE_EPOCH_DATE")
        or datetime.now(timezone.utc).strftime("%Y-%m-%d"),
        help="Date stamped into the catalog (defaults to today in UTC).",
    )
    args = parser.parse_args()

    names = ("channels", "streams", "categories", "countries", "languages", "logos", "feeds")
    api = {name: fetch_json(f"{args.api_base}/{name}.json", args.timeout) for name in names}

    catalog = build_catalog(
        channels=api["channels"],
        streams=api["streams"],
        categories=api["categories"],
        countries=api["countries"],
        logos=api["logos"],
        feeds=api["feeds"],
        languages=api["languages"],
        max_streams=args.max_streams,
    )
    catalog["generatedAt"] = args.generated_at

    output_dir = os.path.dirname(os.path.abspath(args.output))
    os.makedirs(output_dir, exist_ok=True)
    payload = json.dumps(catalog, ensure_ascii=False, separators=(",", ":")) + "\n"
    with open(args.output, "w", encoding="utf-8") as handle:
        handle.write(payload)

    stats = catalog["stats"]
    print(f"wrote {args.output}")
    print(f"channels={stats['channelCount']} streams={stats['streamCount']}")
    print("top categories:")
    for item in stats["categories"][:10]:
        print(f"  {item['id']:<14} {item['count']:>5}  {item['name']}")
    print("top countries:")
    for item in stats["countries"][:10]:
        print(f"  {item['code']:<4} {item['count']:>5}  {item['name']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
