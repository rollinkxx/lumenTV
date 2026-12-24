"""Unit tests for the catalog build helpers. Run with:
    python3 -m unittest discover -s tools -p "test_*.py"
"""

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


class ApplyHealthTest(unittest.TestCase):
    def channel(self, streams):
        return {
            "id": "a",
            "name": "A",
            "categories": ["news"],
            "health": "unknown",
            "streams": [{"url": f"https://e/{index}.m3u8"} for index in range(streams)],
        }

    def health(self, status, index=None, tried=1):
        return {
            "channels": [
                {
                    "id": "a",
                    "status": status,
                    "streamIndex": index,
                    "latencyMs": 321 if status == "ok" else None,
                    "checkedAt": "2026-12-24T15:00:00Z",
                    "streamsTried": tried,
                }
            ]
        }

    def test_verified_stream_moves_first_and_failed_streams_are_dropped(self):
        channel = self.channel(3)
        info = fc.apply_health([channel], self.health("ok", index=1))
        self.assertEqual(1, info["verified"])
        self.assertEqual(1, info["droppedStreams"])
        self.assertEqual("ok", channel["health"])
        self.assertEqual(321, channel["latencyMs"])
        self.assertEqual(
            ["ok", "unknown"],
            [stream["health"] for stream in channel["streams"]],
        )
        self.assertEqual("https://e/1.m3u8", channel["streams"][0]["url"])

    def test_all_failed_streams_are_kept(self):
        channel = self.channel(2)
        fc.apply_health([channel], self.health("fail", tried=2))
        self.assertEqual("fail", channel["health"])
        self.assertEqual(["fail", "fail"], [s["health"] for s in channel["streams"]])

    def test_missing_entry_is_unknown(self):
        channel = self.channel(1)
        fc.apply_health([channel], {"channels": []})
        self.assertEqual("unknown", channel["health"])
        self.assertEqual("unknown", channel["streams"][0]["health"])


if __name__ == "__main__":
    unittest.main()
