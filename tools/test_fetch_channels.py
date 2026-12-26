"""Unit tests for the catalog build helpers. Run with:
    python3 -m unittest discover -s tools -p "test_*.py"
"""

import os
import unittest

import fetch_channels as fc

CATEGORIES = [
    {"id": "news", "name": "News"},
    {"id": "sports", "name": "Sports"},
    {"id": "general", "name": "General"},
]
COUNTRIES = [
    {"code": "CN", "name": "China", "languages": ["zho"]},
    {"code": "GB", "name": "United Kingdom", "languages": ["eng"]},
]
LANGUAGES = {"zho": "Chinese", "eng": "English"}


class ParseM3uTest(unittest.TestCase):
    def test_parses_attributes_and_vlc_headers(self):
        playlist = "\n".join(
            [
                "#EXTM3U",
                '#EXTINF:-1 tvg-id="CCTV1.cn" tvg-logo="https://e/logo.png" '
                'group-title="News",CCTV 1',
                "#EXTVLCOPT:http-user-agent=ExampleUA",
                "#EXTVLCOPT:http-referrer=https://example.com/",
                "https://e/cctv1.m3u8",
                "#EXTINF:-1,No Id Channel",
                "https://e/noid.m3u8",
                "#EXTINF:-1,Bad Format",
                "https://e/stream.flv",
            ]
        )
        entries = fc.parse_m3u(playlist)
        self.assertEqual(2, len(entries))
        first = entries[0]
        self.assertEqual("CCTV1.cn", first["tvgId"])
        self.assertEqual("CCTV 1", first["name"])
        self.assertEqual("News", first["group"])
        self.assertEqual("ExampleUA", first["userAgent"])
        self.assertEqual("https://example.com/", first["referrer"])
        self.assertEqual("https://e/noid.m3u8", entries[1]["url"])

    def test_splits_stream_options_and_html_entities(self):
        playlist = "\n".join(
            [
                "#EXTM3U",
                "#EXTINF:-1,NET TV",
                "http://e/live.m3u8?a=1&amp;b=2|User-Agent=LumenUA&Referer=https://e/",
            ]
        )
        entry = fc.parse_m3u(playlist)[0]
        self.assertEqual("http://e/live.m3u8?a=1&b=2", entry["url"])
        self.assertEqual("LumenUA", entry["userAgent"])
        self.assertEqual("https://e/", entry["referrer"])

    def test_keeps_declared_country_attribute(self):
        playlist = "\n".join(
            [
                "#EXTM3U",
                '#EXTINF:-1 tvg-id="CNBCIndonesia.am" tvg-country="ID" '
                'group-title="Indonesia",CNBC Indonesia',
                "https://e/cnbc.m3u8",
            ]
        )
        self.assertEqual("ID", fc.parse_m3u(playlist)[0]["country"])

    def test_normalizes_quality_suffix_and_resolves_country_hints(self):
        self.assertEqual("CCTV1.cn", fc.normalize_tvg_id("CCTV1.cn@SD"))
        self.assertIsNone(fc.normalize_tvg_id(None))
        self.assertEqual(
            "ID",
            fc.country_from_tvg_id("AngelTV.in@Indonesia", {"ID", "IN"}, {"indonesia": "ID"}),
        )
        self.assertEqual("ID", fc.country_from_tvg_id("TVRIJakarta.id@SD", {"ID"}, {}))
        self.assertEqual("ID", fc.country_from_tvg_id("CelebesTV.id@SD", {"ID", "SD"}, {}))
        self.assertIsNone(fc.country_from_tvg_id("CCTV1.cn", {"ID"}, {}))

    def test_maps_group_to_category_and_country(self):
        self.assertEqual(
            ("news", None),
            fc.resolve_group("News", {"news"}, {}),
        )
        self.assertEqual(
            ("sports", None),
            fc.resolve_group("🏀体育频道", {"sports"}, {}),
        )
        self.assertEqual(
            ("general", "IT"),
            fc.resolve_group("VOD Italy", {"general"}, {"italy": "IT"}),
        )


class CategoryInferenceTest(unittest.TestCase):
    def test_infers_a_topic_from_the_channel_name(self):
        self.assertEqual("news", fc.infer_category_from_name("ABC News Live"))
        self.assertEqual("sports", fc.infer_category_from_name("Sky Sports F1"))
        self.assertEqual("movies", fc.infer_category_from_name("Miramax Movie Channel"))
        self.assertEqual("kids", fc.infer_category_from_name("Kids Zone"))
        self.assertIsNone(fc.infer_category_from_name("CCTV1"))
        self.assertIsNone(fc.infer_category_from_name(None))


class MergeExtraSourcesTest(unittest.TestCase):
    def base_channel(self, channel_id="CCTV1.cn", streams=1):
        return {
            "id": channel_id,
            "name": "CCTV 1",
            "country": "CN",
            "countryName": "China",
            "language": "zho",
            "languageName": "Chinese",
            "categories": ["news"],
            "logo": None,
            "source": "iptv-org",
            "health": "unknown",
            "streams": [
                {"url": f"https://iptv-org/{index}.m3u8", "source": "iptv-org"}
                for index in range(streams)
            ],
        }

    def merge(self, channels, entries):
        return fc.merge_extra_sources(
            channels=channels,
            entries_by_source=entries,
            categories=CATEGORIES,
            countries=COUNTRIES,
            language_names=LANGUAGES,
            max_streams=3,
        )

    def test_existing_channel_gets_new_stream_without_duplicates(self):
        channel = self.base_channel(streams=1)
        entries = {
            "free-tv": [
                {"tvgId": "CCTV1.cn", "name": "CCTV 1", "group": "News",
                 "url": "https://free-tv/cctv1.m3u8", "logo": None,
                 "userAgent": None, "referrer": None},
                {"tvgId": "CCTV1.cn", "name": "CCTV 1", "group": "News",
                 "url": "https://free-tv/cctv1.m3u8", "logo": None,
                 "userAgent": None, "referrer": None},
            ]
        }
        info = self.merge([channel], entries)
        self.assertEqual(1, info["addedStreams"])
        self.assertEqual(0, info["addedChannels"])
        self.assertEqual(2, len(channel["streams"]))
        self.assertEqual("free-tv", channel["streams"][1]["source"])

    def test_new_channel_uses_source_prefix_category_and_country(self):
        entries = {
            "guovin": [
                {"tvgId": "CCTV9.cn", "name": "CCTV 9", "group": "纪录片",
                 "url": "https://guovin/cctv9.m3u8", "logo": "https://e/9.png",
                 "userAgent": None, "referrer": None},
            ]
        }
        channels = []
        info = self.merge(channels, entries)
        self.assertEqual(1, info["addedChannels"])
        added = channels[0]
        self.assertEqual("guovin:CCTV9.cn", added["id"])
        self.assertEqual("guovin", added["source"])
        self.assertEqual(["documentary"], added["categories"])
        self.assertEqual("CN", added["country"])
        self.assertEqual("Chinese", added["languageName"])

    def test_streams_are_capped_at_three(self):
        channel = self.base_channel(streams=3)
        entries = {
            "free-tv": [
                {"tvgId": "CCTV1.cn", "name": "CCTV 1", "group": None,
                 "url": "https://free-tv/extra.m3u8", "logo": None,
                 "userAgent": None, "referrer": None},
            ]
        }
        self.merge([channel], entries)
        self.assertEqual(3, len(channel["streams"]))

    def test_name_and_country_dedupe_mismatched_tvg_id(self):
        channel = self.base_channel("CNBCIndonesia.id")
        channel["name"] = "CNBC Indonesia"
        entries = {
            "free-tv": [
                {"tvgId": "CNBCIndonesia.am", "name": "CNBC Indonesia", "group": "Indonesia",
                 "url": "https://free-tv/cnbc.m3u8", "logo": None,
                 "userAgent": None, "referrer": None, "country": "ID"},
            ]
        }
        info = self.merge([channel], entries)
        self.assertEqual(0, info["addedChannels"])
        self.assertEqual("https://free-tv/cnbc.m3u8", channel["streams"][1]["url"])

    def test_quality_suffix_matches_channel_id(self):
        channel = self.base_channel("TVRIJakarta.id")
        channel["name"] = "TVRI Jakarta"
        entries = {
            "indoiptv": [
                {"tvgId": "TVRIJakarta.id@SD", "name": "TVRI Jakarta (1080p)", "group": "TV Daerah",
                 "url": "https://indoiptv/jakarta.m3u8", "logo": None,
                 "userAgent": None, "referrer": None, "country": None},
            ]
        }
        info = self.merge([channel], entries)
        self.assertEqual(0, info["addedChannels"])
        self.assertEqual(2, len(channel["streams"]))

    def test_default_country_fills_an_entry_without_a_country(self):
        entries = {
            "paratv-fr": [
                {"tvgId": None, "name": "TF1", "group": None,
                 "url": "https://paratv/tf1.m3u8", "logo": None,
                 "userAgent": None, "referrer": None},
            ]
        }
        channels = []
        fc.merge_extra_sources(
            channels=channels,
            entries_by_source=entries,
            categories=CATEGORIES,
            countries=COUNTRIES + [{"code": "FR", "name": "France", "languages": ["fra"]}],
            language_names=LANGUAGES,
            max_streams=3,
            default_countries={"paratv-fr": "FR"},
        )
        self.assertEqual("FR", channels[0]["country"])
        self.assertEqual("general", channels[0]["categories"][0])


class ApplyHealthTest(unittest.TestCase):
    def channel(self, streams):
        return {
            "id": "a",
            "name": "A",
            "categories": ["news"],
            "health": "unknown",
            "streams": [{"url": f"https://e/{index}.m3u8"} for index in range(streams)],
        }

    def health(self, streams, status="ok"):
        return {
            "channels": [
                {
                    "id": "a",
                    "status": status,
                    "streamIndex": next(
                        (item["index"] for item in streams if item["status"] == "ok"),
                        None,
                    ),
                    "latencyMs": 321 if status == "ok" else None,
                    "checkedAt": "2026-12-24T15:00:00Z",
                    "streamsTried": len(streams),
                    "streams": streams,
                }
            ]
        }

    def stream_result(self, index, status, latency=None):
        return {
            "index": index,
            "url": f"https://e/{index}.m3u8",
            "status": status,
            "stage": "segment" if status in ("ok", "geo") else "transport",
            "httpStatus": 200 if status == "ok" else 403 if status == "geo" else None,
            "latencyMs": latency,
            "error": None if status == "ok" else "blocked",
        }

    def test_ok_stream_moves_first_and_all_streams_keep_status(self):
        channel = self.channel(3)
        info = fc.apply_health(
            [channel],
            self.health(
                [
                    self.stream_result(0, "dead"),
                    self.stream_result(1, "ok", 321),
                    self.stream_result(2, "geo"),
                ]
            ),
        )
        self.assertEqual(1, info["verified"])
        self.assertEqual(0, info["droppedStreams"])
        self.assertEqual("ok", channel["health"])
        self.assertEqual(321, channel["latencyMs"])
        self.assertEqual(["ok", "geo", "dead"], [stream["health"] for stream in channel["streams"]])
        self.assertEqual("https://e/1.m3u8", channel["streams"][0]["url"])

    def test_geo_channel_is_visible_and_not_counted_dead(self):
        channel = self.channel(2)
        info = fc.apply_health(
            [channel],
            self.health(
                [self.stream_result(0, "geo"), self.stream_result(1, "dead")],
                status="geo",
            ),
        )
        self.assertEqual(1, info["geo"])
        self.assertEqual(0, info["dead"])
        self.assertEqual("geo", channel["health"])
        self.assertEqual(["geo", "dead"], [stream["health"] for stream in channel["streams"]])

    def test_all_dead_streams_are_kept(self):
        channel = self.channel(2)
        info = fc.apply_health(
            [channel],
            self.health(
                [self.stream_result(0, "dead"), self.stream_result(1, "dead")],
                status="dead",
            ),
        )
        self.assertEqual(1, info["dead"])
        self.assertEqual("dead", channel["health"])
        self.assertEqual(["dead", "dead"], [s["health"] for s in channel["streams"]])

    def test_old_report_without_streams_still_maps_fail_to_dead(self):
        channel = self.channel(3)
        report = {
            "channels": [
                {
                    "id": "a",
                    "status": "fail",
                    "streamIndex": None,
                    "checkedAt": "2026-12-24T15:00:00Z",
                    "streamsTried": 2,
                }
            ]
        }
        fc.apply_health([channel], report)
        self.assertEqual("dead", channel["health"])
        self.assertEqual(["unknown", "dead", "dead"], [s["health"] for s in channel["streams"]])

    def test_missing_entry_is_unknown(self):
        channel = self.channel(1)
        fc.apply_health([channel], {"channels": []})
        self.assertEqual("unknown", channel["health"])
        self.assertEqual("unknown", channel["streams"][0]["health"])

    def test_streams_match_by_url_when_indexes_shift(self):
        channel = self.channel(2)
        shifted = self.stream_result(0, "ok", 77)
        shifted["url"] = "https://e/1.m3u8"
        fc.apply_health([channel], self.health([shifted]))
        by_url = {stream["url"]: stream["health"] for stream in channel["streams"]}
        self.assertEqual("ok", by_url["https://e/1.m3u8"])
        self.assertEqual("unknown", by_url["https://e/0.m3u8"])

    def test_stream_verification_time_comes_from_the_report(self):
        channel = self.channel(1)
        checked = self.stream_result(0, "ok", 120)
        checked["verifiedAt"] = "2026-12-25T10:11:12Z"
        fc.apply_health([channel], self.health([checked]))
        self.assertEqual("2026-12-25T10:11:12Z", channel["streams"][0]["verifiedAt"])
        self.assertEqual(120, channel["streams"][0]["latencyMs"])


class CarryOverTest(unittest.TestCase):
    def test_keeps_missing_channels_and_clears_health(self):
        channels = [{"id": "keep", "name": "Keep", "streams": [{"url": "https://e/a.m3u8"}]}]
        previous = {
            "channels": [
                {"id": "keep", "name": "Keep", "streams": [{"url": "https://e/old.m3u8"}]},
                {
                    "id": "dropped",
                    "name": "Dropped",
                    "health": "ok",
                    "streams": [
                        {"url": "https://e/b.m3u8", "health": "ok", "latencyMs": 12,
                         "verifiedAt": "2026-12-24T00:00:00Z"}
                    ],
                },
                {"id": "empty", "name": "Empty", "streams": []},
            ]
        }
        carried = fc.carry_over_channels(channels, previous)
        self.assertEqual(1, carried)
        self.assertEqual(["keep", "dropped"], [channel["id"] for channel in channels])
        added = channels[1]
        self.assertEqual("unknown", added["health"])
        self.assertNotIn("health", added["streams"][0])
        self.assertNotIn("latencyMs", added["streams"][0])


class StatsTest(unittest.TestCase):
    def test_counts_geo_dead_and_per_source_channels(self):
        channels = [
            {
                "id": "a",
                "name": "A",
                "categories": ["news"],
                "country": "ID",
                "health": "ok",
                "streams": [{"url": "https://e/a.m3u8", "source": "iptv-org"}],
            },
            {
                "id": "b",
                "name": "B",
                "categories": ["news"],
                "country": "ID",
                "health": "geo",
                "streams": [{"url": "https://e/b.m3u8", "source": "iptvid"}],
            },
            {
                "id": "c",
                "name": "C",
                "categories": ["news"],
                "country": "ID",
                "health": "dead",
                "streams": [{"url": "https://e/c.m3u8", "source": "iptvid"}],
            },
        ]
        stats = fc.compute_stats(channels, CATEGORIES, COUNTRIES)
        self.assertEqual(1, stats["verifiedChannels"])
        self.assertEqual(1, stats["geoChannels"])
        self.assertEqual(1, stats["deadChannels"])
        self.assertEqual(2, stats["visibleChannels"])
        by_source = {item["source"]: item for item in stats["sourceSummary"]}
        self.assertEqual((2, 1, 1), (
            by_source["iptvid"]["channels"],
            by_source["iptvid"]["geo"],
            by_source["iptvid"]["dead"],
        ))


class WriteCatalogTest(unittest.TestCase):
    def test_gzip_output_is_deterministic_and_round_trips(self):
        import gzip
        import tempfile

        payload = '{"channels":[]}\n'
        with tempfile.TemporaryDirectory() as directory:
            first = os.path.join(directory, "a.json.gz")
            second = os.path.join(directory, "b.json.gz")
            fc.write_catalog(first, payload)
            fc.write_catalog(second, payload)
            with open(first, "rb") as handle:
                first_bytes = handle.read()
            with open(second, "rb") as handle:
                self.assertEqual(first_bytes, handle.read())
            self.assertEqual(payload, gzip.decompress(first_bytes).decode("utf-8"))


def make_channel(
    channel_id,
    name,
    country="ID",
    streams=(),
    categories=None,
    logo=None,
    language="ind",
    source="iptv-org",
    health="unknown",
    alt_names=None,
):
    channel = {
        "id": channel_id,
        "name": name,
        "country": country,
        "countryName": "Indonesia" if country == "ID" else country,
        "language": language,
        "languageName": "Indonesian" if language == "ind" else None,
        "categories": list(categories or ["general"]),
        "logo": logo,
        "source": source,
        "health": health,
        "streams": [
            {"url": url, "source": stream_source, "health": stream_health}
            for url, stream_source, stream_health in streams
        ],
    }
    if alt_names:
        channel["altNames"] = list(alt_names)
    return channel


class NormalizeChannelNameTest(unittest.TestCase):
    def test_drops_quality_tokens_and_punctuation(self):
        self.assertEqual("tvribali", fc.normalize_channel_name("TVRI Bali"))
        self.assertEqual("tvribali", fc.normalize_channel_name("TVRI Bali HD"))
        self.assertEqual("tvribali", fc.normalize_channel_name("tvri  bali (FHD)"))
        self.assertEqual("cctv1", fc.normalize_channel_name("CCTV-1 4K"))
        self.assertEqual("cctv1", fc.normalize_channel_name("CCTV 1 [HEVC]"))
        self.assertEqual("trans7", fc.normalize_channel_name("Trans 7 H265"))
        self.assertEqual("trans7", fc.normalize_channel_name("Trans7 UHD"))
        self.assertEqual("trans7", fc.normalize_channel_name("Trans7 SD"))
        self.assertEqual("", fc.normalize_channel_name(None))
        self.assertEqual("", fc.normalize_channel_name("((()))"))

    def test_keeps_non_latin_letters(self):
        self.assertEqual("中央电视", fc.normalize_channel_name("中央电视 HD"))

    def test_group_key_uses_name_and_country(self):
        self.assertEqual(("tvribali", "ID"), fc.channel_group_key("TVRI Bali HD", "ID"))
        self.assertNotEqual(
            fc.channel_group_key("TVRI Bali", "ID"),
            fc.channel_group_key("TVRI Bali", "MY"),
        )

    def test_clean_display_name_strips_quality_suffix_only(self):
        self.assertEqual("TVRI Bali", fc.clean_display_name("TVRI Bali HD"))
        self.assertEqual("TVRI Bali", fc.clean_display_name("TVRI Bali (1080p)"))
        self.assertEqual("CCTV 1", fc.clean_display_name("CCTV 1 FHD"))
        self.assertEqual("MNC TV", fc.clean_display_name("MNC TV"))
        self.assertEqual("", fc.clean_display_name("HD"))


class DedupeChannelsTest(unittest.TestCase):
    def test_groups_same_name_and_country(self):
        channels = [
            make_channel("dhanytv:auto.tvri.bali", "TVRI Bali", streams=[("https://e/bali.m3u8", "dhanytv", "unknown")], source="dhanytv"),
            make_channel("indoiptv:TVRIBali.id", "TVRI Bali", streams=[("https://e/bali.m3u8", "indoiptv", "unknown")], source="indoiptv"),
        ]
        merged, info = fc.dedupe_channels(channels)
        self.assertEqual(1, len(merged))
        self.assertEqual(1, info["removedChannels"])
        self.assertEqual(1, len(merged[0]["streams"]))

    def test_same_name_in_different_countries_stays_separate(self):
        channels = [
            make_channel("a", "TVRI Bali", country="ID"),
            make_channel("b", "TVRI Bali", country="MY"),
        ]
        merged, info = fc.dedupe_channels(channels)
        self.assertEqual(2, len(merged))
        self.assertEqual(0, info["removedChannels"])

    def test_unions_streams_and_drops_duplicate_urls(self):
        channels = [
            make_channel("a", "TVRI Bali", streams=[
                ("https://e/one.m3u8", "dhanytv", "unknown"),
                ("https://e/two.m3u8", "dhanytv", "unknown"),
            ], source="dhanytv"),
            make_channel("b", "TVRI Bali", streams=[
                ("https://e/two.m3u8", "indoiptv", "unknown"),
                ("https://e/three.m3u8", "indoiptv", "unknown"),
            ], source="indoiptv"),
        ]
        merged, info = fc.dedupe_channels(channels)
        urls = [stream["url"] for stream in merged[0]["streams"]]
        self.assertEqual(["https://e/one.m3u8", "https://e/two.m3u8", "https://e/three.m3u8"], urls)
        self.assertEqual(1, info["duplicateUrls"])

    def test_merges_categories_logo_and_language(self):
        channels = [
            make_channel(
                "a", "TVRI Bali", categories=["general", "news"], logo=None,
                language=None, source="dhanytv",
            ),
            make_channel(
                "b", "TVRI Bali", categories=["news", "culture"],
                logo="https://e/logo.png", language="ind", source="indoiptv",
            ),
        ]
        merged, _ = fc.dedupe_channels(channels)
        channel = merged[0]
        self.assertEqual(["general", "news", "culture"], channel["categories"])
        self.assertEqual("https://e/logo.png", channel["logo"])
        self.assertEqual("ind", channel["language"])
        self.assertEqual("Indonesian", channel["languageName"])

    def test_health_prefers_ok_then_geo_then_dead(self):
        cases = [
            (["dead", "ok", "geo"], "ok"),
            (["dead", "geo"], "geo"),
            (["dead", "dead"], "dead"),
        ]
        for stream_health, expected in cases:
            channels = [
                make_channel(
                    "a", "TVRI Bali",
                    streams=[(f"https://e/{health}.m3u8", "a", health) for health in stream_health],
                )
            ]
            merged, _ = fc.dedupe_channels(channels)
            self.assertEqual(expected, merged[0]["health"], stream_health)

    def test_stable_id_and_name_do_not_depend_on_source_order(self):
        first = make_channel(
            "dhanytv:auto.tvri.bali", "TVRI Bali HD",
            streams=[("https://e/one.m3u8", "dhanytv", "unknown")], source="dhanytv",
        )
        second = make_channel(
            "indoiptv:TVRIBali.id", "TVRI Bali",
            streams=[("https://e/two.m3u8", "indoiptv", "unknown")], source="indoiptv",
        )
        forward, _ = fc.dedupe_channels([first, second])
        backward, _ = fc.dedupe_channels([second, first])
        self.assertEqual("id:tvri-bali", forward[0]["id"])
        self.assertEqual(forward[0]["id"], backward[0]["id"])
        self.assertEqual("TVRI Bali", forward[0]["name"])
        self.assertEqual(forward[0]["name"], backward[0]["name"])
        self.assertEqual(
            [stream["url"] for stream in forward[0]["streams"]],
            [stream["url"] for stream in backward[0]["streams"]],
        )

    def test_merged_names_stay_searchable(self):
        channels = [
            make_channel("a", "TVRI Bali", alt_names=["TVRI Denpasar"]),
            make_channel("b", "TVRI Bali HD"),
        ]
        merged, _ = fc.dedupe_channels(channels)
        self.assertIn("TVRI Denpasar", merged[0]["altNames"])
        self.assertIn("TVRI Bali HD", merged[0]["altNames"])
        self.assertNotIn("TVRI Bali", merged[0]["altNames"])

    def test_id_collision_between_countries_stays_unique(self):
        channels = [
            make_channel("a", "Metro TV", country="ID"),
            make_channel("b", "Metro TV", country="MY"),
        ]
        merged, _ = fc.dedupe_channels(channels)
        ids = [channel["id"] for channel in merged]
        self.assertEqual(len(ids), len(set(ids)))
        self.assertIn("id:metro-tv-id", ids)
        self.assertIn("id:metro-tv-my", ids)

    def test_empty_normalized_name_never_merges_unrelated_channels(self):
        channels = [
            make_channel("a", "((((", country="ID"),
            make_channel("b", "))))", country="ID"),
        ]
        merged, _ = fc.dedupe_channels(channels)
        self.assertEqual(2, len(merged))


class CurationTest(unittest.TestCase):
    def test_drops_channels_without_ok_or_geo_stream(self):
        channels = [
            make_channel("ok", "A", health="ok", streams=[("https://e/a.m3u8", "s", "ok")]),
            make_channel("geo", "B", health="geo", streams=[("https://e/b.m3u8", "s", "geo")]),
            make_channel("dead", "C", health="dead", streams=[("https://e/c.m3u8", "s", "dead")]),
            make_channel("unknown", "D", health="unknown", streams=[("https://e/d.m3u8", "s", "unknown")]),
        ]
        kept, info = fc.drop_dead_channels(channels)
        self.assertEqual(["ok", "geo"], [channel["id"] for channel in kept])
        self.assertEqual(2, info["droppedChannels"])
        self.assertEqual(0, info["droppedGeoChannels"])

    def test_geo_channel_keeps_its_geo_stream(self):
        channels = [
            make_channel("geo", "B", health="geo", streams=[("https://e/b.m3u8", "s", "geo")]),
        ]
        kept, _ = fc.drop_dead_channels(channels)
        self.assertEqual(1, len(kept))
        self.assertEqual("geo", kept[0]["health"])
        self.assertEqual("geo", kept[0]["streams"][0]["health"])


class VerifiedOnlyTest(unittest.TestCase):
    def test_keeps_only_ok_streams_and_drops_other_channels(self):
        channels = [
            make_channel(
                "ok", "A", health="ok",
                streams=[("https://e/a.m3u8", "s", "ok"), ("https://e/a2.m3u8", "s", "geo")],
            ),
            make_channel("geo", "B", health="geo", streams=[("https://e/b.m3u8", "s", "geo")]),
            make_channel("dead", "C", health="dead", streams=[("https://e/c.m3u8", "s", "dead")]),
        ]
        kept, info = fc.keep_verified_only(channels)
        self.assertEqual(["ok"], [channel["id"] for channel in kept])
        self.assertEqual("ok", kept[0]["health"])
        self.assertEqual(["https://e/a.m3u8"], [stream["url"] for stream in kept[0]["streams"]])
        self.assertEqual(2, info["droppedChannels"])
        self.assertEqual(3, info["droppedStreams"])

    def test_recomputes_latency_from_the_ok_streams(self):
        channel = make_channel(
            "ok", "A", health="ok",
            streams=[("https://e/slow.m3u8", "s", "ok"), ("https://e/fast.m3u8", "s", "ok")],
        )
        channel["streams"][0]["latencyMs"] = 900
        channel["streams"][0]["verifiedAt"] = "2026-12-26T00:00:00Z"
        channel["streams"][1]["latencyMs"] = 120
        channel["streams"][1]["verifiedAt"] = "2026-12-26T00:00:00Z"
        channel["latencyMs"] = 900
        kept, _ = fc.keep_verified_only([channel])
        self.assertEqual(120, kept[0]["latencyMs"])
        self.assertEqual("2026-12-26T00:00:00Z", kept[0]["verifiedAt"])

    def test_channel_without_ok_stream_is_dropped(self):
        channels = [
            make_channel("unknown", "A", health="unknown", streams=[("https://e/a.m3u8", "s", "unknown")]),
        ]
        kept, info = fc.keep_verified_only(channels)
        self.assertEqual([], kept)
        self.assertEqual(1, info["droppedChannels"])


class SourcesOnlyTest(unittest.TestCase):
    def test_main_builds_the_catalog_from_playlists_without_the_channel_api(self):
        import json
        import tempfile
        from unittest import mock

        playlist = "\n".join(
            [
                "#EXTM3U",
                '#EXTINF:-1 tvg-id="CCTV1.cn" group-title="News",CCTV 1',
                "https://e/cctv1.m3u8",
                '#EXTINF:-1 tvg-id="CCTV2.cn" group-title="News",CCTV 2',
                "https://e/cctv2.m3u8",
            ]
        )
        requested = []

        def fake_fetch_json(url, timeout, retries=3, snapshot_path=None):
            requested.append(url.rsplit("/", 1)[-1])
            if url.endswith("categories.json"):
                return [{"id": "news", "name": "News"}]
            if url.endswith("countries.json"):
                return [{"code": "CN", "name": "China", "languages": ["zho"]}]
            if url.endswith("languages.json"):
                return [{"code": "zho", "name": "Chinese"}]
            raise AssertionError(f"unexpected API call: {url}")

        with tempfile.TemporaryDirectory() as directory:
            output = os.path.join(directory, "catalog.json")
            argv = [
                "fetch_channels.py",
                "--sources-only",
                "--extra-source",
                "demo=https://example.test/demo.m3u",
                "--skip-extra-sources",
                "--output",
                output,
                "--generated-at",
                "2026-12-26",
            ]
            with mock.patch.object(fc, "fetch_json", side_effect=fake_fetch_json), \
                    mock.patch.object(fc, "fetch_text", return_value=playlist), \
                    mock.patch.object(fc.sys, "argv", argv):
                self.assertEqual(0, fc.main())
            with open(output, encoding="utf-8") as handle:
                catalog = json.load(handle)

        self.assertEqual(
            ["categories.json", "countries.json", "languages.json"],
            sorted(requested),
        )
        self.assertEqual(2, catalog["stats"]["channelCount"])
        for channel in catalog["channels"]:
            self.assertEqual("demo", channel["source"])
            for stream in channel["streams"]:
                self.assertEqual("demo", stream["source"])


class ApplyToExistingCatalogTest(unittest.TestCase):
    def test_load_catalog_payload_reads_gzip_and_plain_files(self):
        import json
        import tempfile

        payload = {
            "channels": [{"id": "id:a", "name": "A", "streams": []}],
            "stats": {
                "categories": [{"id": "news", "name": "Berita", "count": 1}],
                "countries": [{"code": "ID", "name": "Indonesia", "count": 1}],
            },
        }
        text = json.dumps(payload)
        with tempfile.TemporaryDirectory() as directory:
            gz_path = os.path.join(directory, "catalog.json.gz")
            plain_path = os.path.join(directory, "catalog.json")
            fc.write_catalog(gz_path, text)
            fc.write_catalog(plain_path, text)
            self.assertEqual(payload, fc.load_catalog_payload(gz_path))
            self.assertEqual(payload, fc.load_catalog_payload(plain_path))

    def test_dedupe_is_idempotent_and_keeps_legacy_ids(self):
        channels = [
            make_channel(
                "dhanytv:auto.tvri.bali", "TVRI Bali",
                streams=[("https://e/one.m3u8", "dhanytv", "unknown")], source="dhanytv",
            ),
            make_channel(
                "indoiptv:TVRIBali.id", "TVRI Bali",
                streams=[("https://e/two.m3u8", "indoiptv", "unknown")], source="indoiptv",
            ),
        ]
        once, _ = fc.dedupe_channels(channels)
        twice, _ = fc.dedupe_channels(once)
        self.assertEqual([c["id"] for c in once], [c["id"] for c in twice])
        self.assertEqual(once[0]["legacyIds"], twice[0]["legacyIds"])
        self.assertEqual(2, len(twice[0]["streams"]))


if __name__ == "__main__":
    unittest.main()
