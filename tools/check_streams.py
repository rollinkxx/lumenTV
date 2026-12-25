#!/usr/bin/env python3
"""Probe every catalog channel until a downloadable media fragment is found.

A URL that returns HTTP 200 is not proof that a channel plays. This tool
downloads the playlist, resolves a variant when the URL is a master playlist,
and then fetches the first media fragment. Only a real fragment counts as a
working stream.

Output is a deterministic JSON report (build/health.json by default) sorted by
channel id, with one entry per channel and a summary block.

Usage:
    python3 tools/check_streams.py
    python3 tools/check_streams.py --shard 1/4 --threads 64
    python3 tools/check_streams.py --catalog /tmp/small.json --limit 20
"""

from __future__ import annotations

import argparse
import concurrent.futures
import gzip
import json
import os
import re
import socket
import ssl
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ElementTree
from datetime import datetime, timezone
from typing import Any

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_CATALOG = os.path.join(ROOT, "app", "src", "main", "assets", "channels.json.gzip")
DEFAULT_OUTPUT = os.path.join(ROOT, "build", "health.json")

DEFAULT_USER_AGENT = "LumenTV-Health/1.1 (+https://github.com/rollinkxx/lumenTV)"
PLAYLIST_LIMIT = 256 * 1024
SEGMENT_RANGE = "bytes=0-65535"
MIN_SEGMENT_BYTES = 1024
MAX_SEGMENT_BYTES = 65536
MAX_STREAMS_PER_CHANNEL = 3
MAX_STREAM_FIELD_CHARS = 240

# A failure on one of these hosts is reported as geo rather than dead when the
# connection is refused or times out: the stream is likely alive but restricted
# to Indonesian networks. HTTP 401/403/451 is geo on any host.
INDONESIAN_HOST_SUFFIXES = (
    ".id",
    "dens.tv",
    "cnbcindonesia.com",
    "cnnindonesia.com",
    "detik.com",
    "kompas.tv",
    "mncmedia.co.id",
    "mnc.co.id",
    "mnctv.com",
    "rcti.com",
    "rctiplus.id",
    "sctv.co.id",
    "indosiar.com",
    "trans7.co.id",
    "transtv.co.id",
    "nusantaratv.com",
    "garudatv.com",
    "daaitv.co.id",
    "daaiplus.com",
    "netmedia.co.id",
    "rtv.co.id",
    "indihometv.com",
    "mncnow.id",
)
INDONESIAN_HOST_IPS = ("202.150.172.",)
GEO_HTTP_STATUSES = (401, 403, 451)
DEAD_HTTP_STATUSES = (404, 410)

RE_NETWORK_ERRORS = (
    TimeoutError,
    socket.timeout,
    ConnectionError,
    ssl.SSLError,
    urllib.error.URLError,
)


class ProbeFailure(Exception):
    """A probe step failed. ``stage`` names the step for the report."""

    def __init__(
        self,
        stage: str,
        message: str,
        http_status: int | None = None,
        url: str | None = None,
    ):
        super().__init__(message)
        self.stage = stage
        self.message = message
        self.http_status = http_status
        self.url = url


def _now_iso() -> str:
    return datetime.now(timezone.utc).replace(microsecond=0).isoformat().replace("+00:00", "Z")


def _clip(value: str, limit: int = MAX_STREAM_FIELD_CHARS) -> str:
    text = " ".join(str(value).split())
    return text if len(text) <= limit else text[: limit - 1] + "…"


def _headers(stream: dict[str, Any]) -> dict[str, str]:
    headers = {
        "User-Agent": str(stream.get("userAgent") or DEFAULT_USER_AGENT),
        "Accept": "*/*",
    }
    referrer = stream.get("referrer")
    if referrer:
        headers["Referer"] = str(referrer)
    return headers


def http_get(
    url: str,
    headers: dict[str, str],
    timeout: float,
    max_bytes: int,
    range_header: str | None = None,
    retries: int = 1,
) -> tuple[int, bytes, str]:
    """GET a URL, returning (status, body, content type).

    Transport errors are retried ``retries`` times; HTTP error statuses are
    returned to the caller immediately so a 403 or 404 is never retried.
    """
    attempt = 0
    while True:
        request_headers = dict(headers)
        if range_header:
            request_headers["Range"] = range_header
        request = urllib.request.Request(url, headers=request_headers)
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                body = response.read(max_bytes)
                return response.status, body, response.headers.get("Content-Type", "")
        except urllib.error.HTTPError as exc:
            body = b""
            try:
                body = exc.read(max_bytes)
            except Exception:  # noqa: BLE001 - the body is only used for a hint
                body = b""
            return exc.code, body, exc.headers.get("Content-Type", "") if exc.headers else ""
        except RE_NETWORK_ERRORS as exc:
            if attempt >= retries:
                reason = getattr(exc, "reason", exc)
                if _is_dns_error(reason):
                    raise ProbeFailure(
                        "dns",
                        f"{type(reason).__name__}: {reason}",
                        url=url,
                    ) from exc
                raise ProbeFailure(
                    "transport",
                    f"{type(reason).__name__}: {reason}",
                    url=url,
                ) from exc
            attempt += 1
            time.sleep(0.5)


def _is_dns_error(reason: object) -> bool:
    if isinstance(reason, socket.gaierror):
        return True
    text = str(reason).lower()
    return any(
        marker in text
        for marker in (
            "name or service not known",
            "nodename nor servname",
            "temporary failure in name resolution",
            "no address associated with hostname",
        )
    )


def is_indonesian_host(url: str | None) -> bool:
    if not url:
        return False
    host = (urllib.parse.urlparse(url).hostname or "").lower()
    if not host:
        return False
    if host.startswith(INDONESIAN_HOST_IPS):
        return True
    return any(host == suffix or host.endswith(suffix) for suffix in INDONESIAN_HOST_SUFFIXES)


def classify_failure(failure: ProbeFailure, stream_url: str) -> str:
    """Return ``geo`` or ``dead`` for a failed stream."""
    status = failure.http_status
    if status in GEO_HTTP_STATUSES:
        return "geo"
    if status in DEAD_HTTP_STATUSES:
        return "dead"
    if failure.stage == "dns":
        return "dead"
    if failure.stage == "transport" and is_indonesian_host(failure.url or stream_url):
        return "geo"
    return "dead"


def _decode(body: bytes) -> str:
    return body.decode("utf-8", errors="replace").lstrip("\ufeff \t\r\n")


def _first_playlist_line(text: str) -> str:
    for line in text.splitlines():
        stripped = line.strip()
        if stripped:
            return stripped
    return ""


def _resolve(base_url: str, reference: str) -> str:
    return urllib.parse.urljoin(base_url, reference.strip())


def _media_playlist_target(text: str) -> tuple[str | None, str | None]:
    """Return (segment uri, EXT-X-MAP uri) for a media playlist."""
    lines = [line.strip() for line in text.splitlines()]
    segment: str | None = None
    init: str | None = None
    saw_extinf = False
    for index, line in enumerate(lines):
        if line.startswith("#EXT-X-MAP:"):
            match = re.search(r'URI="([^"]+)"', line)
            if match and init is None:
                init = match.group(1)
            continue
        if line.startswith("#EXTINF"):
            saw_extinf = True
            for follow in lines[index + 1 :]:
                if not follow:
                    continue
                if follow.startswith("#"):
                    if follow.startswith("#EXT-X-MAP:"):
                        match = re.search(r'URI="([^"]+)"', follow)
                        if match and init is None:
                            init = match.group(1)
                    continue
                segment = follow
                break
            if segment:
                break
    if not saw_extinf:
        return None, init
    return segment, init


def _variant_uris(text: str) -> list[str]:
    lines = [line.strip() for line in text.splitlines()]
    variants: list[str] = []
    for index, line in enumerate(lines):
        if not line.startswith("#EXT-X-STREAM-INF"):
            continue
        for follow in lines[index + 1 :]:
            if not follow or follow.startswith("#"):
                continue
            variants.append(follow)
            break
    return variants


def _check_segment(
    url: str,
    headers: dict[str, str],
    timeout: float,
    stage: str,
    min_bytes: int = MIN_SEGMENT_BYTES,
) -> tuple[int, int]:
    status, body, _ = http_get(url, headers, timeout, MAX_SEGMENT_BYTES, SEGMENT_RANGE)
    if status not in (200, 206):
        raise ProbeFailure(stage, f"segmen HTTP {status}", status)
    if len(body) < min_bytes:
        raise ProbeFailure(stage, f"segmen hanya {len(body)} byte", status)
    return status, len(body)


def probe_hls(stream: dict[str, Any], timeout: float) -> dict[str, Any]:
    url = str(stream["url"])
    headers = _headers(stream)
    status, body, content_type = http_get(url, headers, timeout, PLAYLIST_LIMIT)
    if status >= 400:
        raise ProbeFailure("playlist", f"playlist HTTP {status}", status)
    if status not in (200, 206):
        raise ProbeFailure("playlist", f"playlist HTTP {status}", status)
    text = _decode(body)
    first = _first_playlist_line(text)
    if not first.upper().startswith("#EXTM3U"):
        hint = f" (content-type {content_type})" if content_type else ""
        raise ProbeFailure("playlist", f"isi bukan playlist M3U{hint}", status)

    variant_count = 0
    variants = _variant_uris(text)
    if variants:
        variant_count = len(variants)
        variant_error: ProbeFailure | None = None
        for variant in variants:
            variant_url = _resolve(url, variant)
            try:
                v_status, v_body, _ = http_get(variant_url, headers, timeout, PLAYLIST_LIMIT)
                if v_status >= 400 or v_status not in (200, 206):
                    raise ProbeFailure("variant", f"varian HTTP {v_status}", v_status)
                v_text = _decode(v_body)
                if not _first_playlist_line(v_text).upper().startswith("#EXTM3U"):
                    raise ProbeFailure("variant", "varian bukan playlist M3U", v_status)
                if _variant_uris(v_text):
                    continue
                url = variant_url
                text = v_text
                variant_error = None
                break
            except ProbeFailure as exc:
                variant_error = exc
        else:
            raise variant_error or ProbeFailure("variant", "tidak ada varian yang bisa dipakai")
        if variant_error is not None:
            raise variant_error

    segment, init_uri = _media_playlist_target(text)
    segment_url = _resolve(url, segment) if segment else None
    init_url = _resolve(url, init_uri) if init_uri else None
    if not segment_url and not init_url:
        raise ProbeFailure("playlist", "playlist tanpa EXTINF atau EXT-X-MAP")
    errors: list[ProbeFailure] = []
    if segment_url:
        try:
            http_status, size = _check_segment(segment_url, headers, timeout, "segment")
            return {
                "stage": "segment",
                "httpStatus": http_status,
                "fragmentBytes": size,
                "variants": variant_count,
            }
        except ProbeFailure as exc:
            errors.append(exc)
    if init_url:
        try:
            http_status, size = _check_segment(init_url, headers, timeout, "init")
            return {
                "stage": "init",
                "httpStatus": http_status,
                "fragmentBytes": size,
                "variants": variant_count,
            }
        except ProbeFailure as exc:
            errors.append(exc)
    raise errors[-1]


def _templated(
    template: str,
    representation_id: str,
    bandwidth: str,
    number: int,
    time_value: int,
) -> str:
    value = template.replace("$RepresentationID$", representation_id or "0")
    value = value.replace("$Bandwidth$", bandwidth or "0")
    value = value.replace("$Number$", str(number))
    value = re.sub(r"\$Number%0(\d+)d\$", lambda m: str(number).zfill(int(m.group(1))), value)
    value = re.sub(r"\$Time[^$]*\$", str(time_value), value)
    return value


def _mpd_candidates(text: str, mpd_url: str) -> tuple[int, list[str]]:
    root = ElementTree.fromstring(text)  # noqa: S314 - catalog-controlled feed, no entity expansion
    if not root.tag.endswith("MPD"):
        raise ProbeFailure("manifest", "XML bukan MPD", None)
    representations = [element for element in root.iter() if element.tag.endswith("Representation")]
    if not representations:
        raise ProbeFailure("manifest", "MPD tanpa Representation", None)

    def parent_map() -> dict[ElementTree.Element, ElementTree.Element]:
        return {child: parent for parent in root.iter() for child in parent}

    parents = parent_map()
    candidates: list[str] = []

    def template_element(
        element: ElementTree.Element, name: str
    ) -> ElementTree.Element | None:
        current: ElementTree.Element | None = element
        while current is not None:
            for child in current:
                if child.tag.endswith("SegmentTemplate") and child.get(name):
                    return child
            current = parents.get(current)
        return None

    def baseurl_for(element: ElementTree.Element) -> str | None:
        pieces: list[str] = []
        current: ElementTree.Element | None = element
        while current is not None:
            for child in current:
                if child.tag.endswith("BaseURL") and child.text and child.text.strip():
                    pieces.append(child.text.strip())
                    break
            current = parents.get(current)
        if not pieces:
            return None
        return urllib.parse.urljoin(mpd_url, "".join(reversed(pieces)))

    for representation in representations[:4]:
        representation_id = representation.get("id") or ""
        bandwidth = representation.get("bandwidth") or ""
        init_element = template_element(representation, "initialization")
        media_element = template_element(representation, "media")
        template = media_element if media_element is not None else init_element
        start_number = 1
        if template is not None and template.get("startNumber"):
            try:
                start_number = int(str(template.get("startNumber")))
            except ValueError:
                start_number = 1
        time_value = 0
        if template is not None:
            for child in template:
                if child.tag.endswith("SegmentTimeline"):
                    for point in child:
                        if point.tag.endswith("S") and point.get("t"):
                            try:
                                time_value = int(str(point.get("t")))
                            except ValueError:
                                time_value = 0
                            break
                    break
        base = baseurl_for(representation)
        if init_element is not None:
            init_url = urllib.parse.urljoin(
                base or mpd_url,
                _templated(
                    str(init_element.get("initialization")),
                    representation_id,
                    bandwidth,
                    start_number,
                    time_value,
                ),
            )
            candidates.append(init_url)
        if media_element is not None:
            media_url = urllib.parse.urljoin(
                base or mpd_url,
                _templated(
                    str(media_element.get("media")),
                    representation_id,
                    bandwidth,
                    start_number,
                    time_value,
                ),
            )
            candidates.append(media_url)
        for child in representation:
            if child.tag.endswith("SegmentList"):
                for segment in child:
                    if segment.tag.endswith("Initialization") and segment.get("sourceURL"):
                        candidates.append(
                            urllib.parse.urljoin(base or mpd_url, segment.get("sourceURL"))
                        )
                    if segment.tag.endswith("SegmentURL") and segment.get("media"):
                        candidates.append(
                            urllib.parse.urljoin(base or mpd_url, segment.get("media"))
                        )
            if child.tag.endswith("SegmentBase"):
                for base_element in child:
                    if base_element.tag.endswith("Initialization") and base_element.get("sourceURL"):
                        candidates.append(
                            urllib.parse.urljoin(base or mpd_url, base_element.get("sourceURL"))
                        )
        if base:
            candidates.append(base)

    seen: set[str] = set()
    ordered: list[str] = []
    for candidate in candidates:
        if candidate and candidate not in seen:
            seen.add(candidate)
            ordered.append(candidate)
    return len(representations), ordered


def probe_dash(stream: dict[str, Any], timeout: float) -> dict[str, Any]:
    url = str(stream["url"])
    headers = _headers(stream)
    status, body, _ = http_get(url, headers, timeout, PLAYLIST_LIMIT)
    if status >= 400 or status not in (200, 206):
        raise ProbeFailure("manifest", f"manifest HTTP {status}", status)
    text = _decode(body)
    try:
        representation_count, candidates = _mpd_candidates(text, url)
    except ElementTree.ParseError as exc:
        raise ProbeFailure("manifest", f"XML MPD tidak valid: {exc}", status) from exc
    if not candidates:
        raise ProbeFailure("manifest", "MPD tanpa BaseURL atau SegmentTemplate", status)

    last_error: ProbeFailure | None = None
    for candidate in candidates[:8]:
        try:
            http_status, size = _check_segment(candidate, headers, timeout, "media", min_bytes=16)
            return {
                "stage": "media",
                "httpStatus": http_status,
                "fragmentBytes": size,
                "representations": representation_count,
            }
        except ProbeFailure as exc:
            last_error = exc
    raise last_error or ProbeFailure("media", "tidak ada segmen MPD yang bisa diambil", status)


def probe_ts(stream: dict[str, Any], timeout: float) -> dict[str, Any]:
    url = str(stream["url"])
    headers = _headers(stream)
    status, body, _ = http_get(url, headers, timeout, MAX_SEGMENT_BYTES, SEGMENT_RANGE)
    if status >= 400 or status not in (200, 206):
        raise ProbeFailure("segment", f"segmen HTTP {status}", status)
    if len(body) < MIN_SEGMENT_BYTES:
        raise ProbeFailure("segment", f"segmen hanya {len(body)} byte", status)
    if body[0] != 0x47:
        raise ProbeFailure("segment", "bukan transport stream (sync byte bukan 0x47)", status)
    return {"stage": "segment", "httpStatus": status, "fragmentBytes": len(body)}


def probe_stream(stream: dict[str, Any], timeout: float) -> dict[str, Any]:
    path = urllib.parse.urlparse(str(stream["url"])).path.lower()
    file_name = path.rsplit("/", 1)[-1].split(";", 1)[0]
    started = time.monotonic()
    if file_name.endswith(".mpd"):
        result = probe_dash(stream, timeout)
    elif file_name.endswith(".ts"):
        result = probe_ts(stream, timeout)
    else:
        result = probe_hls(stream, timeout)
    result["latencyMs"] = int((time.monotonic() - started) * 1000)
    return result


def _retryable_failure(failure: ProbeFailure) -> bool:
    """A definite HTTP answer (geo or gone) is never retried."""
    status = failure.http_status
    return status not in GEO_HTTP_STATUSES and status not in DEAD_HTTP_STATUSES


def probe_stream_with_attempts(
    stream: dict[str, Any],
    timeout: float,
    attempts: int,
) -> dict[str, Any]:
    """Probe one stream, retrying transport and server errors up to ``attempts``."""
    attempts = max(1, int(attempts))
    last: ProbeFailure | None = None
    for attempt in range(1, attempts + 1):
        try:
            result = probe_stream(stream, timeout)
            result["attempts"] = attempt
            return result
        except ProbeFailure as exc:
            last = exc
            exc.attempts = attempt
            if not _retryable_failure(exc) or attempt >= attempts:
                raise
            time.sleep(min(2.0, 0.4 * attempt))
    raise last or ProbeFailure("transport", "probe gagal tanpa alasan")


def probe_channel(
    channel: dict[str, Any],
    timeout: float,
    max_streams: int,
    attempts: int = 1,
) -> dict[str, Any]:
    checked_at = _now_iso()
    streams = [stream for stream in channel.get("streams") or [] if stream.get("url")]
    if not streams:
        return {
            "id": channel.get("id"),
            "name": channel.get("name"),
            "status": "dead",
            "streamIndex": None,
            "url": None,
            "stage": "no-stream",
            "httpStatus": None,
            "latencyMs": None,
            "error": "channel tanpa stream",
            "checkedAt": checked_at,
            "streamsTried": 0,
            "streams": [],
        }

    results: list[dict[str, Any]] = []
    for index, stream in enumerate(streams[:max_streams]):
        url = str(stream["url"])
        stream_checked_at = _now_iso()
        try:
            result = probe_stream_with_attempts(stream, timeout, attempts)
            results.append(
                {
                    "index": index,
                    "url": url,
                    "status": "ok",
                    "stage": result["stage"],
                    "httpStatus": result["httpStatus"],
                    "latencyMs": result["latencyMs"],
                    "attempts": result["attempts"],
                    "verifiedAt": stream_checked_at,
                    "error": None,
                }
            )
        except ProbeFailure as exc:
            results.append(
                {
                    "index": index,
                    "url": url,
                    "status": classify_failure(exc, url),
                    "stage": exc.stage,
                    "httpStatus": exc.http_status,
                    "latencyMs": None,
                    "attempts": getattr(exc, "attempts", 1),
                    "verifiedAt": None,
                    "error": _clip(exc.message),
                }
            )
        except Exception as exc:  # noqa: BLE001 - one bad stream must not abort a shard
            results.append(
                {
                    "index": index,
                    "url": url,
                    "status": "dead",
                    "stage": "internal",
                    "httpStatus": None,
                    "latencyMs": None,
                    "attempts": 1,
                    "verifiedAt": None,
                    "error": _clip(f"{type(exc).__name__}: {exc}"),
                }
            )

    ok = next((item for item in results if item["status"] == "ok"), None)
    geo = next((item for item in results if item["status"] == "geo"), None)
    chosen = ok or geo or results[0]
    status = "ok" if ok else "geo" if geo else "dead"
    return {
        "id": channel.get("id"),
        "name": channel.get("name"),
        "status": status,
        "streamIndex": chosen["index"] if status in ("ok", "geo") else None,
        "url": chosen["url"],
        "stage": chosen["stage"],
        "httpStatus": chosen["httpStatus"],
        "latencyMs": chosen["latencyMs"] if status == "ok" else None,
        "error": chosen["error"],
        "checkedAt": checked_at,
        "streamsTried": len(results),
        "streams": results,
    }


def load_catalog(path: str) -> list[dict[str, Any]]:
    with open(path, "rb") as handle:
        raw = handle.read()
    if path.endswith((".gz", ".gzip")):
        raw = gzip.decompress(raw)
    payload = json.loads(raw.decode("utf-8"))
    channels = payload.get("channels") if isinstance(payload, dict) else None
    if not isinstance(channels, list):
        raise SystemExit(f"{path} tidak berisi daftar channels")
    return channels


def select_shard(channels: list[dict[str, Any]], shard: str | None) -> tuple[list[dict[str, Any]], dict[str, int] | None]:
    if not shard:
        return channels, None
    parts = shard.split("/")
    if len(parts) != 2:
        raise SystemExit("--shard harus berbentuk i/n, misalnya 1/4")
    index, total = int(parts[0]), int(parts[1])
    if total < 1 or not 1 <= index <= total:
        raise SystemExit("--shard di luar jangkauan")
    selected = [channel for position, channel in enumerate(channels) if position % total == index - 1]
    return selected, {"index": index, "total": total}


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--catalog", default=DEFAULT_CATALOG)
    parser.add_argument("--output", default=DEFAULT_OUTPUT)
    parser.add_argument("--threads", type=int, default=48, help="Concurrent probes, 32-64.")
    parser.add_argument("--timeout", type=float, default=9.0, help="Per-request timeout in seconds.")
    parser.add_argument("--max-streams", type=int, default=MAX_STREAMS_PER_CHANNEL)
    parser.add_argument(
        "--attempts",
        type=int,
        default=3,
        help="Tries per stream; definite HTTP geo/gone answers are never retried.",
    )
    parser.add_argument("--shard", default=None, help="Shard i/n (1-based), for example 2/4.")
    parser.add_argument("--limit", type=int, default=None, help="Only probe the first N channels.")
    parser.add_argument("--quiet", action="store_true")
    args = parser.parse_args()

    threads = max(32, min(64, args.threads)) if args.threads else 48
    channels = load_catalog(args.catalog)
    channels = sorted(channels, key=lambda channel: str(channel.get("id")))
    channels, shard = select_shard(channels, args.shard)
    if args.limit is not None:
        channels = channels[: args.limit]

    started = time.monotonic()
    checked_at = _now_iso()
    results: list[dict[str, Any]] = []
    done = 0
    lock = threading.Lock()

    if not args.quiet:
        print(
            f"probing {len(channels)} channels with {threads} threads"
            + (f" shard {shard['index']}/{shard['total']}" if shard else ""),
            file=sys.stderr,
        )

    with concurrent.futures.ThreadPoolExecutor(max_workers=threads) as pool:
        futures = {
            pool.submit(probe_channel, channel, args.timeout, args.max_streams, args.attempts): channel
            for channel in channels
        }
        for future in concurrent.futures.as_completed(futures):
            results.append(future.result())
            with lock:
                done += 1
                if not args.quiet and done % 100 == 0:
                    elapsed = time.monotonic() - started
                    ok = sum(1 for item in results if item["status"] == "ok")
                    geo = sum(1 for item in results if item["status"] == "geo")
                    dead = sum(1 for item in results if item["status"] == "dead")
                    print(
                        f"  {done}/{len(channels)} ok={ok} geo={geo} dead={dead} "
                        f"elapsed={elapsed:.0f}s",
                        file=sys.stderr,
                    )

    results.sort(key=lambda item: str(item["id"]))
    duration = time.monotonic() - started
    ok_count = sum(1 for item in results if item["status"] == "ok")
    geo_count = sum(1 for item in results if item["status"] == "geo")
    dead_count = sum(1 for item in results if item["status"] == "dead")
    by_stage: dict[str, int] = {}
    for item in results:
        if item["status"] != "ok":
            by_stage[item["stage"]] = by_stage.get(item["stage"], 0) + 1

    report = {
        "checkedAt": checked_at,
        "params": {
            "threads": threads,
            "timeoutSec": args.timeout,
            "maxStreams": args.max_streams,
            "attemptsPerStream": max(1, args.attempts),
            "playlistLimitBytes": PLAYLIST_LIMIT,
            "segmentRange": SEGMENT_RANGE,
            "minSegmentBytes": MIN_SEGMENT_BYTES,
            "catalog": os.path.relpath(os.path.abspath(args.catalog), ROOT),
            "shard": shard,
        },
        "summary": {
            "total": len(results),
            "ok": ok_count,
            "geo": geo_count,
            "dead": dead_count,
            "fail": geo_count + dead_count,
            "durationSec": round(duration, 1),
            "failByStage": dict(sorted(by_stage.items())),
        },
        "channels": results,
    }

    output_dir = os.path.dirname(os.path.abspath(args.output))
    os.makedirs(output_dir, exist_ok=True)
    with open(args.output, "w", encoding="utf-8") as handle:
        json.dump(report, handle, ensure_ascii=False, indent=1, sort_keys=False)
        handle.write("\n")

    if not args.quiet:
        print(
            f"checked={len(results)} ok={ok_count} geo={geo_count} dead={dead_count} "
            f"duration={duration:.0f}s -> {args.output}",
            file=sys.stderr,
        )
    return 0


if __name__ == "__main__":
    sys.exit(main())
