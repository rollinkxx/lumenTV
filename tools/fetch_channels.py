#!/usr/bin/env python3
"""Build the LumenTV channel catalog from public playlist sources.

The output is written to app/src/main/assets/channels.json.gzip in a compact,
stable order so that re-running the script against the same source snapshot
produces a minimal diff.

Sources:
    * public M3U playlists from independent GitHub repositories and FAST
      services (see ``SOURCES``)
    * the public iptv-org API for category, country, and language metadata only

Usage:
    python3 tools/fetch_channels.py
    python3 tools/fetch_channels.py --sources-only --candidate-streams 5
    python3 tools/fetch_channels.py --sources-only --health build/health-merged.json --verified-only
    python3 tools/fetch_channels.py --generated-at 2026-01-01
    python3 tools/fetch_channels.py --snapshot-dir /tmp/iptv-snapshot
"""

from __future__ import annotations

import argparse
import gzip
import html
import io
import json
import os
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timezone
from typing import Any, Iterable

API_BASE = "https://iptv-org.github.io/api"
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_OUTPUT = os.path.join(ROOT, "app", "src", "main", "assets", "channels.json.gzip")

# Only these container formats are supported by the player.
VALID_SUFFIXES = (".m3u8", ".mpd", ".ts")
LOGO_FORMATS = ("PNG", "JPEG", "WEBP")

# Public M3U playlists from independent sources. Each one was verified to
# return HTTP 200 with a real M3U body and to parse into at least 20 entries
# before being added here. The third field is the country a playlist is scoped
# to; it fills in channels whose entries carry no tvg-id or tvg-country.
SOURCES = (
    # East Asia: Chinese-language playlists that publish public HTTP(S) feeds.
    ("fanmingming", "https://raw.githubusercontent.com/fanmingming/live/main/tv/m3u/ipv6.m3u", "CN"),
    ("vbskycn", "https://raw.githubusercontent.com/vbskycn/iptv/master/tv/iptv4.m3u", "CN"),
    ("ccsh", "https://raw.githubusercontent.com/CCSH/IPTV/main/live.m3u", "CN"),
    ("akira", "https://raw.githubusercontent.com/akiralereal/iptv/main/IPTV.m3u", "CN"),
    ("akira-overseas", "https://raw.githubusercontent.com/akiralereal/iptv/main/IPTV-overseas.m3u", None),
    ("drangjchen", "https://raw.githubusercontent.com/drangjchen/IPTV/main/M3U/Global.m3u", None),
    # South Asia.
    ("bdix", "https://raw.githubusercontent.com/abusaeeidx/Mrgify-BDIX-IPTV/main/playlist.m3u", "BD"),
    ("india-vip", "https://raw.githubusercontent.com/Mrbotrx/BD-OTT-PLAYLIST/main/india/India_vip.m3u", "IN"),
    # Europe.
    ("m3upt", "https://raw.githubusercontent.com/LITUATUI/M3UPT/main/M3U/M3UPT.m3u", None),
    ("paratv-fr", "https://raw.githubusercontent.com/Paradise-91/ParaTV/main/playlists/paratv/group/france/france.m3u", "FR"),
    ("iptv-italia", "https://raw.githubusercontent.com/Tundrak/IPTV-Italia/main/iptvita.m3u", "IT"),
    ("openiptv-italy", "https://raw.githubusercontent.com/xN1ckuz/OpenIPTVItaly/main/OpenIPTVItaly.m3u", "IT"),
    ("hayatiptv", "https://raw.githubusercontent.com/hayatiptv/iptv/master/index.m3u", None),
    # Oceania and worldwide FAST services.
    ("mjh-au", "https://i.mjh.nz/au/all/raw-tv.m3u8", "AU"),
    ("mjh-nz", "https://i.mjh.nz/nz/raw-tv.m3u8", "NZ"),
    ("mjh-world", "https://i.mjh.nz/all/raw-tv.m3u8", None),
    # Americas.
    ("br-fta", "https://raw.githubusercontent.com/joaoguidugli/FTA-IPTV-Brasil/master/playlist.m3u8", "BR"),
    ("plex-all", "https://raw.githubusercontent.com/amazeyourself/m3u/main/Plex/all.m3u", None),
    ("doms9", "https://raw.githubusercontent.com/doms9/iptv/default/M3U8/TV.m3u8", None),
)

# Display names that differ between public playlists and the name viewers expect.
CANONICAL_CHANNEL_NAMES = {
    "MNC TV (RCTI+)": "MNCTV",
    "MNC TV": "MNCTV",
    "RTV (Indihome)": "RTV",
}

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

# group-title from the extra playlists mapped to iptv-org category ids.
GROUP_CATEGORIES = {
    "news": "news", "berita": "news", "新闻": "news", "新聞": "news",
    "sports": "sports", "sport": "sports", "体育": "sports", "體育": "sports",
    "movies": "movies", "movie": "movies", "film": "movies", "电影": "movies",
    "影视": "movies", "影視": "movies",
    "series": "series", "电视剧": "series", "電視劇": "series",
    "music": "music", "音乐": "music", "音樂": "music",
    "kids": "kids", "children": "kids", "child": "kids", "少儿": "kids",
    "少兒": "kids", "儿童": "kids", "兒童": "kids",
    "animation": "animation", "cartoon": "animation", "动画": "animation",
    "動畫": "animation",
    "documentary": "documentary", "docs": "documentary", "纪录": "documentary",
    "紀錄": "documentary",
    "education": "education", "教育": "education",
    "entertainment": "entertainment", "综艺": "entertainment", "綜藝": "entertainment",
    "娱乐": "entertainment", "娛樂": "entertainment",
    "general": "general", "综合": "general", "綜合": "general", "央视": "general",
    "央視": "general", "卫视": "general", "衛視": "general", "地方": "general",
    "港澳台": "general", "国内": "general", "國內": "general", "国际": "general",
    "國際": "general",
    "religious": "religious", "religion": "religious", "宗教": "religious",
    "business": "business", "财经": "business", "財經": "business",
    "cooking": "cooking", "food": "cooking", "美食": "cooking",
    "travel": "travel", "旅游": "travel", "旅遊": "travel",
    "weather": "weather", "天气": "weather", "天氣": "weather",
    "shop": "shop", "shopping": "shop", "购物": "shop", "購物": "shop",
    "family": "family", "comedy": "comedy", "喜剧": "comedy", "喜劇": "comedy",
    "culture": "culture", "文化": "culture", "science": "science", "科学": "science",
    "auto": "auto", "汽车": "science", "legislative": "legislative",
    "public": "public", "relax": "relax", "outdoor": "outdoor",
    "lifestyle": "lifestyle",
    # Indonesian group titles used by the country playlists.
    "nasional": "general", "daerah": "general", "olahraga": "sports",
    "religi": "religious", "edukasi": "education",
}

COUNTRY_ALIASES = {"uk": "GB", "en": "GB"}
QUALITY_TAGS = {"SD", "HD", "UHD", "FHD", "4K"}
# Group tokens that are also two-letter country codes but never name a country.
COUNTRY_TOKEN_BLOCKLIST = {"tv", "vod", "radio", "live", "hd", "sd", "fhd", "uhd", "4k", "8k"}

# Playlists without a group-title (FAST services) still name their channels, so
# a conservative keyword match gives them a topic category instead of "other".
NAME_CATEGORY_KEYWORDS = (
    ("news", "news"),
    ("noticias", "news"),
    ("sport", "sports"),
    ("deportes", "sports"),
    ("movie", "movies"),
    ("film", "movies"),
    ("cinema", "movies"),
    ("kids", "kids"),
    ("cartoon", "animation"),
    ("anime", "animation"),
    ("music", "music"),
    ("documentary", "documentary"),
    ("comedy", "comedy"),
    ("weather", "weather"),
    ("travel", "travel"),
    ("food", "cooking"),
    ("cooking", "cooking"),
    ("shop", "shop"),
    ("religio", "religious"),
    ("church", "religious"),
    ("education", "education"),
    ("drama", "series"),
    ("series", "series"),
    ("nature", "documentary"),
    ("motor", "auto"),
)


def infer_category_from_name(name: str | None) -> str | None:
    text = str(name or "").casefold()
    for keyword, category in NAME_CATEGORY_KEYWORDS:
        if keyword in text:
            return category
    return None


def fetch_json(
    url: str,
    timeout: int,
    retries: int = 3,
    snapshot_path: str | None = None,
) -> Any:
    if snapshot_path and os.path.exists(snapshot_path):
        with open(snapshot_path, encoding="utf-8") as handle:
            return json.load(handle)
    last_error: Exception | None = None
    for attempt in range(1, retries + 1):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "lumentv-catalog/1.1"})
            with urllib.request.urlopen(request, timeout=timeout) as response:
                payload = json.load(response)
            if snapshot_path:
                os.makedirs(os.path.dirname(snapshot_path), exist_ok=True)
                with open(snapshot_path, "w", encoding="utf-8") as handle:
                    json.dump(payload, handle, ensure_ascii=False)
            return payload
        except (urllib.error.URLError, TimeoutError, json.JSONDecodeError) as exc:
            last_error = exc
            if attempt < retries:
                time.sleep(attempt * 2)
    raise RuntimeError(f"failed to download {url}: {last_error}")


def fetch_text(url: str, timeout: int, retries: int = 3, snapshot_path: str | None = None) -> str:
    if snapshot_path and os.path.exists(snapshot_path):
        with open(snapshot_path, encoding="utf-8") as handle:
            return handle.read()
    last_error: Exception | None = None
    for attempt in range(1, retries + 1):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "lumentv-catalog/1.1"})
            with urllib.request.urlopen(request, timeout=timeout) as response:
                text = response.read().decode("utf-8", errors="replace")
            if snapshot_path:
                os.makedirs(os.path.dirname(snapshot_path), exist_ok=True)
                with open(snapshot_path, "w", encoding="utf-8") as handle:
                    handle.write(text)
            return text
        except (urllib.error.URLError, TimeoutError) as exc:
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
    path = parsed.path.lower()
    file_name = path.rsplit("/", 1)[-1].split(";", 1)[0]
    return path.endswith(VALID_SUFFIXES) or file_name.endswith(VALID_SUFFIXES)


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


def _split_stream_options(line: str) -> tuple[str, dict[str, str]]:
    """Split Kodi-style ``url|User-Agent=...&Referer=...`` stream lines."""
    if "|" not in line:
        return html.unescape(line.strip()), {}
    raw_url, raw_options = line.split("|", 1)
    options: dict[str, str] = {}
    for part in re.split(r"[&|]", raw_options):
        if "=" not in part:
            continue
        key, value = part.split("=", 1)
        key = key.strip().lower()
        if key in ("user-agent", "http-user-agent"):
            options["user-agent"] = value.strip()
        elif key in ("referer", "referrer", "http-referrer", "http-referer"):
            options["referrer"] = value.strip()
    return html.unescape(raw_url.strip()), options


def parse_m3u(text: str) -> list[dict[str, Any]]:
    """Parse an extended M3U playlist into stream entries."""
    entries: list[dict[str, Any]] = []
    pending: dict[str, Any] | None = None
    for raw in text.splitlines():
        line = raw.strip().lstrip("\ufeff")
        if not line:
            continue
        if line.startswith("#EXTINF"):
            attributes = dict(re.findall(r'([A-Za-z0-9-]+)="([^"]*)"', line))
            display = line.split(",", 1)[1].strip() if "," in line else ""
            pending = {
                "tvgId": (attributes.get("tvg-id") or "").strip() or None,
                "name": display or (attributes.get("tvg-name") or "").strip(),
                "logo": (attributes.get("tvg-logo") or "").strip() or None,
                "group": (attributes.get("group-title") or "").strip() or None,
                "country": (attributes.get("tvg-country") or "").strip() or None,
                "userAgent": None,
                "referrer": None,
            }
            continue
        if pending is None:
            continue
        if line.startswith("#EXTVLCOPT:"):
            option = line[len("#EXTVLCOPT:") :]
            if "=" in option:
                key, value = option.split("=", 1)
                key = key.strip().lower()
                value = value.strip().strip('"')
                if key in ("http-user-agent", "user-agent"):
                    pending["userAgent"] = value
                elif key in ("http-referrer", "http-referer", "referrer"):
                    pending["referrer"] = value
            continue
        if line.startswith("#EXTHTTP:"):
            try:
                payload = json.loads(line[len("#EXTHTTP:") :])
            except json.JSONDecodeError:
                payload = {}
            if isinstance(payload, dict):
                pending["userAgent"] = (
                    payload.get("user-agent") or payload.get("User-Agent") or pending["userAgent"]
                )
                pending["referrer"] = (
                    payload.get("referrer")
                    or payload.get("referer")
                    or payload.get("Referer")
                    or pending["referrer"]
                )
            continue
        if line.startswith("#"):
            continue
        url, options = _split_stream_options(line)
        if options.get("user-agent"):
            pending["userAgent"] = options["user-agent"]
        if options.get("referrer"):
            pending["referrer"] = options["referrer"]
        if is_valid_stream_url(url):
            pending["url"] = url
            entries.append(pending)
        pending = None
    return entries


GROUP_KEYWORDS = (
    ("体育", "sports"),
    ("運動", "sports"),
    ("电影", "movies"),
    ("電影", "movies"),
    ("影视", "movies"),
    ("影視", "movies"),
    ("电视剧", "series"),
    ("電視劇", "series"),
    ("动画", "animation"),
    ("動畫", "animation"),
    ("少儿", "kids"),
    ("少兒", "kids"),
    ("儿童", "kids"),
    ("兒童", "kids"),
    ("音乐", "music"),
    ("音樂", "music"),
    ("新闻", "news"),
    ("新聞", "news"),
    ("纪录", "documentary"),
    ("紀錄", "documentary"),
    ("教育", "education"),
    ("财经", "business"),
    ("財經", "business"),
    ("购物", "shop"),
    ("購物", "shop"),
    ("综艺", "entertainment"),
    ("綜藝", "entertainment"),
    ("娱乐", "entertainment"),
    ("娛樂", "entertainment"),
    ("旅游", "travel"),
    ("旅遊", "travel"),
    ("美食", "cooking"),
    ("天气", "weather"),
    ("天氣", "weather"),
    ("宗教", "religious"),
    ("戏曲", "culture"),
    ("戲曲", "culture"),
)


def normalize_group(group: str | None) -> list[str]:
    """Strip emoji and punctuation from a group-title and split it into tokens."""
    if not group:
        return []
    cleaned = re.sub(r"[^0-9A-Za-z\u4e00-\u9fff]+", " ", group).casefold().strip()
    return [token for token in cleaned.split() if token]


def country_name_index(countries: list[dict[str, Any]]) -> dict[str, str]:
    index: dict[str, str] = {}
    for country in countries:
        code = str(country["code"])
        index[code.casefold()] = code
        if country.get("name"):
            index[str(country["name"]).casefold()] = code
    for code, name in COUNTRY_NAMES_ID.items():
        index.setdefault(name.casefold(), code)
    return index


def resolve_group(
    group: str | None,
    valid_categories: set[str],
    country_index: dict[str, str],
) -> tuple[str, str | None]:
    """Map a group-title to (category id, country code)."""
    tokens = normalize_group(group)
    if not tokens:
        return "other", None

    for token in tokens:
        mapped = GROUP_CATEGORIES.get(token)
        if mapped and (mapped in valid_categories or mapped == "other"):
            return mapped, None

    joined = " ".join(tokens)
    for keyword, category in GROUP_KEYWORDS:
        if keyword in joined:
            return category, None

    for token in tokens:
        if token in valid_categories:
            return token, None

    for token in tokens:
        if token in COUNTRY_TOKEN_BLOCKLIST:
            continue
        code = country_index.get(token)
        if code:
            # A group that only names a country holds general-interest channels.
            return "general", code

    return "other", None


def normalize_tvg_id(tvg_id: str | None) -> str | None:
    """Strip the quality suffix used by the country playlists (``.id@SD``)."""
    if not tvg_id:
        return None
    cleaned = tvg_id.strip().split("@", 1)[0].strip()
    return cleaned or None


def channel_name_key(name: str | None) -> str:
    """Reduce a display name to a comparison key without quality decorations."""
    if not name:
        return ""
    cleaned = re.sub(r"[\[(].*?[\])]", " ", name)
    cleaned = re.sub(r"(?i)\b(hd|fhd|uhd|sd|4k|1080p|720p|576p|480p)\b", " ", cleaned)
    return re.sub(r"[^0-9a-z\u4e00-\u9fff]+", "", cleaned.casefold())


def country_from_tvg_id(
    tvg_id: str | None,
    country_codes: set[str],
    country_index: dict[str, str] | None = None,
) -> str | None:
    if not tvg_id:
        return None
    if "@" in tvg_id:
        hint = tvg_id.rsplit("@", 1)[1].strip()
        # iptv-org writes quality tags such as ".id@SD"; only a real country
        # hint like "@Indonesia" should win over the tvg-id suffix.
        if hint.upper() not in QUALITY_TAGS:
            if len(hint) == 2 and hint.upper() in country_codes:
                return hint.upper()
            if country_index:
                code = country_index.get(hint.casefold())
                if code and code in country_codes:
                    return code
    normalized = normalize_tvg_id(tvg_id)
    if not normalized or "." not in normalized:
        return None
    suffix = normalized.rsplit(".", 1)[-1].strip()
    if not suffix:
        return None
    code = suffix.upper()
    if len(code) == 2 and code in country_codes:
        return code
    alias = COUNTRY_ALIASES.get(suffix.lower())
    if alias and alias in country_codes:
        return alias
    return None


def country_from_entry(
    entry: dict[str, Any],
    country_codes: set[str],
    country_index: dict[str, str],
) -> str | None:
    declared = str(entry.get("country") or "").strip()
    if declared:
        if len(declared) == 2 and declared.upper() in country_codes:
            return declared.upper()
        code = country_index.get(declared.casefold())
        if code and code in country_codes:
            return code
    return country_from_tvg_id(entry.get("tvgId"), country_codes, country_index)


def slug(value: str) -> str:
    cleaned = re.sub(r"[^a-z0-9]+", "-", value.casefold()).strip("-")
    return cleaned or "channel"


QUALITY_TOKEN_RE = re.compile(
    r"(?i)(?<![0-9a-z])(?:fhd|uhd|hevc|h265|h\.265|x265|x264|hd|sd|4k|8k)(?![0-9a-z])"
)
BRACKET_RE = re.compile(r"[\[(（].*?[\])）]")


def clean_display_name(name: str | None) -> str:
    """Drop quality decorations without touching the official channel name."""
    if not name:
        return ""
    cleaned = BRACKET_RE.sub(" ", name)
    cleaned = QUALITY_TOKEN_RE.sub(" ", cleaned)
    cleaned = re.sub(r"\s+", " ", cleaned).strip(" -|:·")
    return cleaned.strip()


def normalize_channel_name(name: str | None) -> str:
    """Comparison key: quality tokens removed, letters and digits only."""
    return "".join(ch for ch in clean_display_name(name).casefold() if ch.isalnum())


def channel_group_key(name: str | None, country: str | None) -> tuple[str, str]:
    return normalize_channel_name(name), str(country or "").upper()


def channel_id_slug(value: str) -> str:
    text = "".join(ch if ch.isalnum() else "-" for ch in value.casefold())
    return re.sub(r"-{2,}", "-", text).strip("-") or "channel"


def _merged_health(streams: list[dict[str, Any]]) -> str:
    statuses = [str(stream.get("health") or "unknown") for stream in streams]
    if "ok" in statuses:
        return "ok"
    if "geo" in statuses:
        return "geo"
    if statuses and all(status == "dead" for status in statuses):
        return "dead"
    return "unknown"


def _display_name(members: list[dict[str, Any]]) -> str:
    candidates = []
    for channel in members:
        cleaned = clean_display_name(str(channel.get("name") or ""))
        if cleaned:
            candidates.append(
                (0 if channel.get("source") == "iptv-org" else 1, len(cleaned), cleaned)
            )
    if candidates:
        return min(candidates)[2]
    return str(members[0].get("name") or members[0].get("id"))


def _assign_channel_ids(groups: list[list[dict[str, Any]]]) -> list[str]:
    bases = [channel_id_slug(_display_name(members)) for members in groups]
    counts: dict[str, int] = {}
    for base in bases:
        counts[base] = counts.get(base, 0) + 1
    assigned: list[str] = []
    used: set[str] = set()
    for base, members in zip(bases, groups):
        candidate = base
        if counts[base] > 1:
            country = str(members[0].get("country") or "").lower()
            candidate = f"{base}-{country}" if country else f"{base}-intl"
        unique = candidate
        suffix = 2
        while unique in used:
            unique = f"{candidate}-{suffix}"
            suffix += 1
        used.add(unique)
        assigned.append(f"id:{unique}")
    return assigned


def dedupe_channels(
    channels: list[dict[str, Any]],
    max_streams: int | None = None,
) -> tuple[list[dict[str, Any]], dict[str, int]]:
    """Merge channels that share a normalized name inside one country.

    The merged channel keeps every distinct URL, the union of its categories,
    the first non-empty logo, the first known language, and a health status
    derived from its streams (ok > geo > dead). Its id comes from the name and
    country only, so the same channel keeps its id when sources change.
    """
    grouped: dict[tuple[str, str], list[dict[str, Any]]] = {}
    for channel in channels:
        name_key = normalize_channel_name(channel.get("name"))
        country = str(channel.get("country") or "").upper()
        # A name that normalizes to nothing cannot identify a channel, so it
        # stays alone instead of collapsing every nameless row together.
        key = (name_key, country) if name_key else ("", f"#{channel.get('id')}")
        grouped.setdefault(key, []).append(channel)

    keys = sorted(grouped)
    groups = [
        sorted(grouped[key], key=lambda channel: str(channel.get("id"))) for key in keys
    ]
    ids = _assign_channel_ids(groups)

    merged_channels: list[dict[str, Any]] = []
    removed_channels = 0
    duplicate_urls = 0
    removed_streams = 0
    merged_groups = 0

    for channel_id, members in zip(ids, groups):
        if len(members) > 1:
            merged_groups += 1
            removed_channels += len(members) - 1

        streams: list[dict[str, Any]] = []
        seen_urls: set[str] = set()
        for member in members:
            for stream in member.get("streams") or []:
                url = str(stream.get("url") or "")
                if not url:
                    continue
                if url in seen_urls:
                    duplicate_urls += 1
                    removed_streams += 1
                    continue
                seen_urls.add(url)
                streams.append(dict(stream))

        categories: list[str] = []
        for member in members:
            for category in member.get("categories") or []:
                if category not in categories:
                    categories.append(category)
        if not categories:
            categories = ["other"]

        logo = next(
            (
                str(member["logo"])
                for member in sorted(
                    members, key=lambda item: item.get("source") != "iptv-org"
                )
                if member.get("logo")
            ),
            None,
        )
        language = next(
            (
                (member.get("language"), member.get("languageName"))
                for member in members
                if member.get("language")
            ),
            (None, None),
        )
        country = next(
            (
                (member.get("country"), member.get("countryName"))
                for member in members
                if member.get("country")
            ),
            (None, None),
        )
        display_name = _display_name(members)
        alt_names = set()
        for member in members:
            for name in member.get("altNames") or []:
                alt_names.add(str(name))
            member_name = str(member.get("name") or "")
            if member_name and member_name != display_name:
                alt_names.add(member_name)
        alt_names.discard(display_name)

        legacy_ids = sorted(
            {
                str(member.get("id"))
                for member in members
                if str(member.get("id")) != channel_id
            }
            | {
                str(legacy)
                for member in members
                for legacy in member.get("legacyIds") or []
                if str(legacy) != channel_id
            }
        )
        sources = {str(member.get("source")) for member in members if member.get("source")}
        source = "iptv-org" if "iptv-org" in sources else (
            sorted(sources)[0] if sources else None
        )

        entry: dict[str, Any] = {
            "id": channel_id,
            "name": display_name,
            "country": country[0],
            "countryName": country[1],
            "language": language[0],
            "languageName": language[1],
            "categories": categories,
            "logo": logo,
            "source": source,
            "health": _merged_health(streams),
            "streams": streams,
        }
        if max_streams is not None and len(streams) > max_streams:
            removed_streams += len(streams) - max_streams
            entry["streams"] = streams[:max_streams]
        ok_latencies = [
            (int(stream["latencyMs"]), stream.get("verifiedAt"))
            for stream in entry["streams"]
            if stream.get("health") == "ok" and stream.get("latencyMs") is not None
        ]
        if ok_latencies:
            entry["latencyMs"], entry["verifiedAt"] = min(ok_latencies)
        if alt_names:
            entry["altNames"] = sorted(alt_names)
        if legacy_ids:
            entry["legacyIds"] = legacy_ids
        merged_channels.append(entry)

    info = {
        "mergedGroups": merged_groups,
        "removedChannels": removed_channels,
        "duplicateUrls": duplicate_urls,
        "removedStreams": removed_streams,
        "uniqueUrls": len(
            {str(stream["url"]) for channel in merged_channels for stream in channel["streams"]}
        ),
    }
    return merged_channels, info


def drop_dead_channels(
    channels: list[dict[str, Any]],
) -> tuple[list[dict[str, Any]], dict[str, int]]:
    """Curate the catalog: a channel without an ok or geo stream is removed."""
    kept: list[dict[str, Any]] = []
    dropped = 0
    dropped_geo = 0
    for channel in channels:
        status = str(channel.get("health") or "unknown")
        if status in ("ok", "geo"):
            kept.append(channel)
            continue
        dropped += 1
        if any(str(stream.get("health")) == "geo" for stream in channel.get("streams") or []):
            dropped_geo += 1
    return kept, {"droppedChannels": dropped, "droppedGeoChannels": dropped_geo}


def keep_verified_only(
    channels: list[dict[str, Any]],
) -> tuple[list[dict[str, Any]], dict[str, int]]:
    """Keep only channels with an ok stream and only their ok streams.

    A channel without a stream that delivered a media fragment is removed, so
    the shipped catalog never advertises a channel the probe could not play.
    """
    kept: list[dict[str, Any]] = []
    dropped_channels = 0
    dropped_streams = 0
    for channel in channels:
        streams = channel.get("streams") or []
        ok_streams = [stream for stream in streams if str(stream.get("health")) == "ok"]
        if not ok_streams:
            dropped_channels += 1
            dropped_streams += len(streams)
            continue
        dropped_streams += len(streams) - len(ok_streams)
        channel["streams"] = ok_streams
        channel["health"] = "ok"
        latencies = [
            (int(stream["latencyMs"]), stream.get("verifiedAt"))
            for stream in ok_streams
            if stream.get("latencyMs") is not None
        ]
        if latencies:
            latency, verified_at = min(latencies, key=lambda item: item[0])
            channel["latencyMs"] = latency
            channel["verifiedAt"] = verified_at or channel.get("verifiedAt")
        else:
            channel.pop("latencyMs", None)
            channel["verifiedAt"] = ok_streams[0].get("verifiedAt") or channel.get("verifiedAt")
        kept.append(channel)
    return kept, {"droppedChannels": dropped_channels, "droppedStreams": dropped_streams}


def merge_extra_sources(
    channels: list[dict[str, Any]],
    entries_by_source: dict[str, list[dict[str, Any]]],
    categories: list[dict[str, Any]],
    countries: list[dict[str, Any]],
    language_names: dict[str, str],
    max_streams: int,
    default_countries: dict[str, str] | None = None,
) -> dict[str, int]:
    """Merge extra playlist entries into the catalog.

    A stream joins an existing channel when its normalized tvg-id matches the
    channel id, then when its normalized display name matches exactly one
    channel. Otherwise a new channel is created with an id prefixed by the
    source name. The same URL is never added to a channel twice.
    """
    valid_categories = {str(category["id"]) for category in categories}
    country_by_code = {str(country["code"]): country for country in countries}
    country_codes = set(country_by_code)
    country_index = country_name_index(countries)

    by_id: dict[str, dict[str, Any]] = {channel["id"].casefold(): channel for channel in channels}
    by_tvg: dict[str, dict[str, Any]] = {
        channel["id"].casefold(): channel for channel in channels
    }
    name_candidates: dict[str, list[dict[str, Any]]] = {}
    for channel in channels:
        key = channel_name_key(str(channel.get("name") or ""))
        if key:
            name_candidates.setdefault(key, []).append(channel)
    by_name: dict[str, dict[str, Any]] = {
        key: items[0] for key, items in name_candidates.items() if len(items) == 1
    }
    urls_by_channel: dict[str, set[str]] = {
        channel["id"]: {str(stream["url"]) for stream in channel["streams"]}
        for channel in channels
    }
    added_streams = 0
    added_channels = 0
    touched_channels = 0

    for source in sorted(entries_by_source):
        for entry in entries_by_source[source]:
            tvg_key = (normalize_tvg_id(entry.get("tvgId")) or "").casefold() or None
            target = by_tvg.get(tvg_key) if tvg_key else None

            if target is None:
                target = by_name.get(channel_name_key(entry.get("name")))

            if target is None:
                local = normalize_tvg_id(entry.get("tvgId")) or slug(entry.get("name") or "")
                channel_id = f"{source}:{local}"
                if channel_id.casefold() in by_id:
                    channel_id = f"{source}:{slug(entry.get('name') or '')}-{added_channels}"
                category, group_country = resolve_group(
                    entry.get("group"), valid_categories, country_index
                )
                if category == "other":
                    category = infer_category_from_name(entry.get("name")) or "general"
                country_code = (
                    country_from_entry(entry, country_codes, country_index)
                    or group_country
                    or (default_countries or {}).get(source)
                )
                country = country_by_code.get(country_code) if country_code else None
                language_code = None
                if country:
                    country_languages = [str(code) for code in (country.get("languages") or [])]
                    language_code = country_languages[0] if country_languages else None
                target = {
                    "id": channel_id,
                    "name": entry.get("name") or channel_id,
                    "country": country_code,
                    "countryName": (
                        COUNTRY_NAMES_ID.get(country_code, str(country["name"])) if country else None
                    ),
                    "language": language_code,
                    "languageName": language_names.get(language_code) if language_code else None,
                    "categories": [category],
                    "logo": entry.get("logo"),
                    "source": source,
                    "health": "unknown",
                    "streams": [],
                }
                channels.append(target)
                by_id[channel_id.casefold()] = target
                if tvg_key:
                    by_tvg[tvg_key] = target
                name_key = channel_name_key(target["name"])
                if name_key:
                    by_name.setdefault(name_key, target)
                urls_by_channel[channel_id] = set()
                added_channels += 1

            known_urls = urls_by_channel.setdefault(target["id"], set())
            url = str(entry["url"])
            if url in known_urls:
                continue
            known_urls.add(url)
            stream: dict[str, Any] = {"url": url, "source": source}
            if entry.get("userAgent"):
                stream["userAgent"] = str(entry["userAgent"])
            if entry.get("referrer"):
                stream["referrer"] = str(entry["referrer"])
            target["streams"].append(stream)
            added_streams += 1
            touched_channels += 1

    for channel in channels:
        channel["streams"] = channel["streams"][:max_streams]

    return {
        "addedChannels": added_channels,
        "addedStreams": added_streams,
        "touchedChannels": touched_channels,
    }


def apply_health(
    channels: list[dict[str, Any]],
    health: dict[str, Any],
) -> dict[str, int]:
    """Apply per-stream probe results and keep every stream with its status."""
    results = {
        str(item.get("id")): item
        for item in (health.get("channels") or [])
        if item.get("id")
    }
    counts = {"ok": 0, "geo": 0, "dead": 0, "unknown": 0}
    dropped = 0
    rank = {"ok": 0, "geo": 1, "unknown": 2, "dead": 3}

    for channel in channels:
        streams = channel.get("streams") or []
        entry = results.get(channel["id"])
        if entry is None:
            for stream in streams:
                stream["health"] = "unknown"
            channel["health"] = "unknown"
            counts["unknown"] += 1
            continue

        checked_at = entry.get("checkedAt")
        per_stream = {
            int(item.get("index")): item
            for item in (entry.get("streams") or [])
            if isinstance(item.get("index"), int)
        }
        per_url = {
            str(item.get("url")): item
            for item in (entry.get("streams") or [])
            if item.get("url")
        }
        if per_stream:
            for index, stream in enumerate(streams):
                stream_url = str(stream.get("url") or "")
                item = per_url.get(stream_url)
                if item is None:
                    indexed = per_stream.get(index)
                    if indexed is not None and (
                        not indexed.get("url") or str(indexed.get("url")) == stream_url
                    ):
                        item = indexed
                if item is None:
                    stream["health"] = "unknown"
                    continue
                status = str(item.get("status") or "dead")
                if status not in ("ok", "geo", "dead"):
                    status = "dead"
                stream["health"] = status
                if status == "ok":
                    stream["latencyMs"] = item.get("latencyMs")
                    stream["verifiedAt"] = item.get("verifiedAt") or checked_at
                else:
                    stream.pop("latencyMs", None)
                    stream.pop("verifiedAt", None)
        else:
            # Older reports only carry the first successful stream index.
            success_index = entry.get("streamIndex")
            tried = int(entry.get("streamsTried") or 0)
            for index, stream in enumerate(streams):
                if entry.get("status") == "ok" and index == success_index:
                    stream["health"] = "ok"
                    stream["latencyMs"] = entry.get("latencyMs")
                    stream["verifiedAt"] = checked_at
                elif entry.get("status") == "ok":
                    stream["health"] = "unknown"
                else:
                    stream["health"] = "dead" if index < tried else "unknown"

        statuses = [str(stream.get("health") or "unknown") for stream in streams]
        if "ok" in statuses:
            status = "ok"
            latencies = [
                int(stream.get("latencyMs"))
                for stream in streams
                if stream.get("health") == "ok" and stream.get("latencyMs") is not None
            ]
            channel["latencyMs"] = min(latencies) if latencies else None
        elif "geo" in statuses:
            status = "geo"
            channel.pop("latencyMs", None)
        elif "dead" in statuses:
            status = "dead"
            channel.pop("latencyMs", None)
        else:
            status = "unknown"
            channel.pop("latencyMs", None)
        channel["health"] = status
        channel["verifiedAt"] = checked_at
        counts[status] += 1

        ordered = sorted(
            enumerate(streams),
            key=lambda pair: (
                rank.get(str(pair[1].get("health") or "unknown"), 2),
                pair[0],
            ),
        )
        channel["streams"] = [stream for _, stream in ordered]

    return {
        "verified": counts["ok"],
        "geo": counts["geo"],
        "dead": counts["dead"],
        "unknown": counts["unknown"],
        "droppedStreams": dropped,
    }


def compute_stats(
    channels: list[dict[str, Any]],
    categories: list[dict[str, Any]],
    countries: list[dict[str, Any]],
) -> dict[str, Any]:
    category_order = {str(c["id"]): index for index, c in enumerate(categories)}
    category_names = {
        str(c["id"]): CATEGORY_NAMES_ID.get(str(c["id"]), str(c["name"])) for c in categories
    }
    category_names["other"] = "Lainnya"
    category_index = {**category_order, "other": len(categories)}
    country_by_code = {str(c["code"]): c for c in countries}

    category_counts: dict[str, int] = {}
    country_counts: dict[str, int] = {}
    url_counts: dict[str, int] = {}
    stream_total = 0
    for channel in channels:
        for stream in channel["streams"]:
            stream_total += 1
            url = str(stream.get("url") or "")
            if url:
                url_counts[url] = url_counts.get(url, 0) + 1
        for category in channel["categories"]:
            category_counts[category] = category_counts.get(category, 0) + 1
        code = channel.get("country")
        if code:
            country_counts[str(code)] = country_counts.get(str(code), 0) + 1

    category_summary = [
        {"id": cid, "name": category_names.get(cid, cid), "count": count}
        for cid, count in sorted(
            category_counts.items(),
            key=lambda item: (-item[1], category_index.get(item[0], 999), item[0]),
        )
    ]

    country_summary = [
        {
            "code": code,
            "name": COUNTRY_NAMES_ID.get(
                code,
                str(country_by_code[code]["name"]) if code in country_by_code else code,
            ),
            "count": count,
        }
        for code, count in country_counts.items()
    ]
    country_summary.sort(key=lambda item: (-item["count"], item["name"].casefold(), item["code"]))

    status_counts = {"ok": 0, "geo": 0, "dead": 0, "unknown": 0}
    source_channels: dict[str, list[dict[str, Any]]] = {}
    for channel in channels:
        status = str(channel.get("health") or "unknown")
        status_counts[status if status in status_counts else "unknown"] += 1
        sources = {
            str(stream.get("source"))
            for stream in channel.get("streams") or []
            if stream.get("source")
        }
        for source in sources:
            source_channels.setdefault(source, []).append(channel)

    source_summary = []
    for source, members in source_channels.items():
        counts = {"ok": 0, "geo": 0, "dead": 0, "unknown": 0}
        for channel in members:
            status = str(channel.get("health") or "unknown")
            counts[status if status in counts else "unknown"] += 1
        source_summary.append({"source": source, "channels": len(members), **counts})
    source_summary.sort(key=lambda item: (-item["channels"], item["source"]))

    return {
        "channelCount": len(channels),
        "streamCount": stream_total,
        "uniqueUrls": len(url_counts),
        "duplicateUrls": sum(1 for count in url_counts.values() if count > 1),
        "verifiedChannels": status_counts["ok"],
        "geoChannels": status_counts["geo"],
        "deadChannels": status_counts["dead"],
        "unknownChannels": status_counts["unknown"],
        "visibleChannels": status_counts["ok"] + status_counts["geo"],
        "sourceSummary": source_summary,
        "categories": category_summary,
        "countries": country_summary,
    }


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
            entry: dict[str, Any] = {"url": str(stream["url"]), "source": "iptv-org"}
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
            "source": "iptv-org",
            "health": "unknown",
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

    return {
        "version": 1,
        "generatedAt": "",
        "stats": {},
        "channels": catalog_channels,
    }


def carry_over_channels(
    channels: list[dict[str, Any]],
    previous: dict[str, Any],
) -> int:
    """Keep channels that upstream dropped so the catalog never shrinks.

    Their probe fields are cleared; the next health run decides whether they
    still play. Existing channels are never replaced.
    """
    known = {channel["id"] for channel in channels}
    carried = 0
    for channel in previous.get("channels") or []:
        channel_id = channel.get("id")
        if not channel_id or channel_id in known:
            continue
        if not channel.get("streams"):
            continue
        entry = json.loads(json.dumps(channel))
        entry["health"] = "unknown"
        for stream in entry.get("streams") or []:
            for field in ("health", "latencyMs", "verifiedAt"):
                stream.pop(field, None)
        channels.append(entry)
        known.add(channel_id)
        carried += 1
    return carried


def write_catalog(path: str, payload: str) -> None:
    """Write the catalog, gzip-compressed when the path ends with .gz or .gzip.

    The gzip header keeps mtime 0 and no file name so two runs with the same
    inputs produce identical bytes.
    """
    data = payload.encode("utf-8")
    if not path.endswith((".gz", ".gzip")):
        with open(path, "wb") as handle:
            handle.write(data)
        return
    buffer = io.BytesIO()
    with gzip.GzipFile(fileobj=buffer, mode="wb", mtime=0, filename="") as archive:
        archive.write(data)
    with open(path, "wb") as handle:
        handle.write(buffer.getvalue())


def load_catalog_payload(path: str) -> dict[str, Any]:
    """Read a catalog JSON file, decompressing it when the name ends with .gz/.gzip."""
    with open(path, "rb") as handle:
        raw = handle.read()
    if path.endswith((".gz", ".gzip")):
        raw = gzip.decompress(raw)
    payload = json.loads(raw.decode("utf-8"))
    if not isinstance(payload, dict) or not isinstance(payload.get("channels"), list):
        raise SystemExit(f"{path} tidak berisi daftar channels")
    return payload


def write_final_catalog(
    channels: list[dict[str, Any]],
    categories: list[dict[str, Any]],
    countries: list[dict[str, Any]],
    args: argparse.Namespace,
    dedupe_info: dict[str, int] | None = None,
    carry_info: int = 0,
    health_info: dict[str, int] | None = None,
    curation_info: dict[str, int] | None = None,
    merge_info: dict[str, int] | None = None,
    entries_by_source: dict[str, list[dict[str, Any]]] | None = None,
    verified_info: dict[str, int] | None = None,
) -> None:
    for channel in channels:
        channel["streams"] = channel["streams"][: args.max_streams]

    stats = compute_stats(channels, categories, countries)
    catalog = {
        "version": 1,
        "generatedAt": args.generated_at,
        "stats": stats,
        "channels": channels,
    }
    output_dir = os.path.dirname(os.path.abspath(args.output))
    os.makedirs(output_dir, exist_ok=True)
    payload = json.dumps(catalog, ensure_ascii=False, separators=(",", ":")) + "\n"
    write_catalog(args.output, payload)

    print(f"wrote {args.output}")
    print(
        f"channels={stats['channelCount']} streams={stats['streamCount']} "
        f"uniqueUrls={stats['uniqueUrls']} duplicateUrls={stats['duplicateUrls']} "
        f"ok={stats['verifiedChannels']} geo={stats['geoChannels']} "
        f"dead={stats['deadChannels']} unknown={stats['unknownChannels']}"
    )
    if entries_by_source is not None:
        print(
            "extra sources: "
            + ", ".join(
                f"{source}={len(entries)} entries"
                for source, entries in sorted(entries_by_source.items())
            )
        )
    if merge_info is not None:
        print(
            f"merged: channels+{merge_info['addedChannels']} streams+{merge_info['addedStreams']} "
            f"touched={merge_info['touchedChannels']}"
        )
    if dedupe_info is not None:
        print(
            f"deduped: groups={dedupe_info['mergedGroups']} "
            f"removedChannels={dedupe_info['removedChannels']} "
            f"duplicateUrls={dedupe_info['duplicateUrls']} "
            f"removedStreams={dedupe_info['removedStreams']} "
            f"uniqueUrls={dedupe_info['uniqueUrls']}"
        )
    if carry_info:
        print(f"carried over: {carry_info} channels dropped by upstream")
    if health_info is not None:
        print(
            f"health: ok={health_info['verified']} geo={health_info['geo']} "
            f"dead={health_info['dead']} unknown={health_info['unknown']} "
            f"droppedStreams={health_info['droppedStreams']}"
        )
    if curation_info is not None:
        print(
            f"curated: droppedChannels={curation_info['droppedChannels']} "
            f"droppedGeoChannels={curation_info['droppedGeoChannels']}"
        )
    if verified_info is not None:
        print(
            f"verified-only: droppedChannels={verified_info['droppedChannels']} "
            f"droppedStreams={verified_info['droppedStreams']}"
        )
    if stats.get("sourceSummary"):
        print("per source (channels with at least one stream from source):")
        for item in stats["sourceSummary"]:
            print(
                f"  {item['source']:<18} {item['channels']:>5} channels "
                f"ok={item['ok']:<5} geo={item['geo']:<4} dead={item['dead']:<5} "
                f"unknown={item['unknown']}"
            )
    print("top categories:")
    for item in stats["categories"][:10]:
        print(f"  {item['id']:<14} {item['count']:>5}  {item['name']}")
    print("top countries:")
    for item in stats["countries"][:10]:
        print(f"  {item['code']:<4} {item['count']:>5}  {item['name']}")


def apply_to_existing_catalog(args: argparse.Namespace) -> int:
    """Apply probe results and curation to an already deduped catalog.

    This is the second half of the two-step pipeline: probe the candidate, then
    apply the merged report without downloading the sources again.
    """
    payload = load_catalog_payload(args.from_catalog)
    stats = payload.get("stats") or {}
    categories = [
        {"id": str(item.get("id")), "name": str(item.get("name") or item.get("id"))}
        for item in stats.get("categories") or []
        if item.get("id")
    ]
    countries = [
        {"code": str(item.get("code")), "name": str(item.get("name") or item.get("code"))}
        for item in stats.get("countries") or []
        if item.get("code")
    ]
    channels, dedupe_info = dedupe_channels(
        payload["channels"], max_streams=args.candidate_streams or args.max_streams
    )
    channels.sort(key=lambda c: (str(c["name"]).casefold(), str(c["id"])))

    health_info = None
    if args.health:
        health_info = apply_health(channels, load_catalog_payload(args.health))

    curation_info = None
    if args.drop_dead:
        channels, curation_info = drop_dead_channels(channels)

    write_final_catalog(
        channels=channels,
        categories=categories,
        countries=countries,
        args=args,
        dedupe_info=dedupe_info,
        health_info=health_info,
        curation_info=curation_info,
    )
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--api-base", default=API_BASE)
    parser.add_argument("--output", default=DEFAULT_OUTPUT)
    parser.add_argument("--max-streams", type=int, default=3)
    parser.add_argument(
        "--candidate-streams",
        type=int,
        default=None,
        help=(
            "Streams kept per channel before health filtering (defaults to "
            "--max-streams). Probes can use a larger budget so a working stream "
            "from an added source survives the final cap."
        ),
    )
    parser.add_argument("--timeout", type=int, default=60)
    parser.add_argument(
        "--generated-at",
        default=os.environ.get("SOURCE_DATE_EPOCH_DATE")
        or datetime.now(timezone.utc).strftime("%Y-%m-%d"),
        help="Date stamped into the catalog (defaults to today in UTC).",
    )
    parser.add_argument(
        "--snapshot-dir",
        default=None,
        help="Cache downloads here and reuse them on the next run.",
    )
    parser.add_argument(
        "--extra-source",
        action="append",
        default=None,
        metavar="ID=URL",
        help="Additional M3U playlist source. Can be repeated.",
    )
    parser.add_argument("--skip-extra-sources", action="store_true")
    parser.add_argument(
        "--sources-only",
        action="store_true",
        help=(
            "Build the catalog from the M3U playlists only. The iptv-org API is "
            "used for category, country, and language metadata, never for channels."
        ),
    )
    parser.add_argument(
        "--verified-only",
        action="store_true",
        help=(
            "After --health, keep only channels with an ok stream and only their "
            "ok streams. Geo and dead channels are removed."
        ),
    )
    parser.add_argument(
        "--health",
        default=None,
        help="Health report from tools/check_streams.py to merge into the catalog.",
    )
    parser.add_argument(
        "--carry-over",
        default=None,
        help=(
            "Previous catalog whose channels are kept when upstream removed them. "
            "Their health fields are reset and they are probed again."
        ),
    )
    parser.add_argument(
        "--drop-dead",
        action="store_true",
        help=(
            "Curate after the health merge: remove channels whose streams are all "
            "dead. Geo channels stay, so the catalog keeps an ok or geo stream."
        ),
    )
    parser.add_argument(
        "--from-catalog",
        default=None,
        metavar="PATH",
        help=(
            "Start from an existing catalog (JSON or .json.gz) instead of downloading "
            "sources, then apply --health, --drop-dead, and --max-streams. This is the "
            "second step after probing a candidate catalog."
        ),
    )
    args = parser.parse_args()
    candidate_streams = args.candidate_streams or args.max_streams
    if args.from_catalog:
        return apply_to_existing_catalog(args)

    def snapshot(name: str) -> str | None:
        if not args.snapshot_dir:
            return None
        return os.path.join(args.snapshot_dir, name)

    names = ("channels", "streams", "categories", "countries", "languages", "logos", "feeds")
    if args.sources_only:
        names = ("categories", "countries", "languages")
    api = {
        name: fetch_json(
            f"{args.api_base}/{name}.json",
            args.timeout,
            snapshot_path=snapshot(f"api-{name}.json"),
        )
        for name in names
    }

    if args.sources_only:
        catalog: dict[str, Any] = {
            "version": 1,
            "generatedAt": "",
            "stats": {},
            "channels": [],
        }
    else:
        catalog = build_catalog(
            channels=api["channels"],
            streams=api["streams"],
            categories=api["categories"],
            countries=api["countries"],
            logos=api["logos"],
            feeds=api["feeds"],
            languages=api["languages"],
            max_streams=candidate_streams,
        )

    sources: list[tuple[str, str]] = []
    default_countries: dict[str, str] = {}
    if not args.skip_extra_sources:
        for source_id, source_url, default_country in SOURCES:
            sources.append((source_id, source_url))
            if default_country:
                default_countries[source_id] = default_country
    if args.extra_source:
        for item in args.extra_source:
            if "=" not in item:
                raise SystemExit("--extra-source harus berbentuk ID=URL")
            source_id, source_url = item.split("=", 1)
            sources.append((source_id.strip(), source_url.strip()))

    entries_by_source: dict[str, list[dict[str, Any]]] = {}
    for source_id, source_url in sources:
        text = fetch_text(
            source_url,
            args.timeout,
            snapshot_path=snapshot(f"source-{source_id}.m3u8"),
        )
        entries = parse_m3u(text)
        if entries:
            entries_by_source[source_id] = entries

    language_names = {str(item["code"]): str(item["name"]) for item in api["languages"]}
    merge_info = merge_extra_sources(
        channels=catalog["channels"],
        entries_by_source=entries_by_source,
        categories=api["categories"],
        countries=api["countries"],
        language_names=language_names,
        max_streams=candidate_streams,
        default_countries=default_countries,
    )

    carry_info = 0
    if args.carry_over:
        with open(args.carry_over, "rb") as handle:
            raw = handle.read()
        if args.carry_over.endswith((".gz", ".gzip")):
            raw = gzip.decompress(raw)
        carry_info = carry_over_channels(catalog["channels"], json.loads(raw.decode("utf-8")))

    for channel in catalog["channels"]:
        canonical = CANONICAL_CHANNEL_NAMES.get(str(channel.get("name") or ""))
        if canonical:
            channel["name"] = canonical

    catalog["channels"], dedupe_info = dedupe_channels(
        catalog["channels"], max_streams=candidate_streams
    )
    catalog["channels"].sort(key=lambda c: (str(c["name"]).casefold(), str(c["id"])))

    health_info = None
    if args.health:
        with open(args.health, encoding="utf-8") as handle:
            health_report = json.load(handle)
        health_info = apply_health(catalog["channels"], health_report)

    curation_info = None
    if args.drop_dead:
        catalog["channels"], curation_info = drop_dead_channels(catalog["channels"])

    verified_info = None
    if args.verified_only:
        catalog["channels"], verified_info = keep_verified_only(catalog["channels"])

    write_final_catalog(
        channels=catalog["channels"],
        categories=api["categories"],
        countries=api["countries"],
        args=args,
        dedupe_info=dedupe_info,
        carry_info=carry_info,
        health_info=health_info,
        curation_info=curation_info,
        merge_info=merge_info,
        entries_by_source=entries_by_source,
        verified_info=verified_info,
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
