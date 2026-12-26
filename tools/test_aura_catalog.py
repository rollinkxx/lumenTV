"""Unit tests for the Aura TV channel list importer and mapper. Run with:
    python3 -m unittest discover -s tools -p "test_*.py"
"""

import gzip
import hashlib
import json
import os
import tempfile
import unittest

import aura_catalog as ac
import fetch_aura_channels as fa

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSET = os.path.join(ROOT, "app", "src", "main", "assets", "channels.json.gzip")
AURA_DATA = os.path.join(ROOT, "tools", "data", "aura_channels.json")


def aura_entry(name, group="SPORTS", tvg_id=None):
    return {"name": name, "tvg_id": tvg_id or name, "group": group}


def catalog_channel(
    channel_id,
    name,
    country,
    health,
    stream_count=1,
    categories=("general",),
):
    return {
        "id": channel_id,
        "name": name,
        "country": country,
        "countryName": country,
        "categories": list(categories),
        "source": "iptv-org",
        "health": health,
        "streams": [
            {
                "url": f"https://example.test/{channel_id}-{index}.m3u8",
                "source": "iptv-org",
                "health": health,
            }
            for index in range(stream_count)
        ],
    }


def load_asset():
    with open(ASSET, "rb") as handle:
        return json.loads(gzip.decompress(handle.read()))["channels"]


class FetchAuraPayloadTest(unittest.TestCase):
    def test_accepts_the_documented_shape(self):
        payload = {"channels": [aura_entry("RCTI", "INDONESIA")]}
        channels = fa.validate_payload(payload)
        self.assertEqual(1, len(channels))
        self.assertEqual("RCTI", channels[0]["name"])
        self.assertEqual("INDONESIA", channels[0]["group"])

    def test_rejects_a_payload_without_the_channels_list(self):
        with self.assertRaises(fa.AuraPayloadError):
            fa.validate_payload({"items": []})
        with self.assertRaises(fa.AuraPayloadError):
            fa.validate_payload([])

    def test_rejects_entries_with_a_missing_or_empty_field(self):
        for broken in (
            {"tvg_id": "X", "group": "SPORTS"},
            {"name": "  ", "tvg_id": "X", "group": "SPORTS"},
            {"name": "X", "group": "SPORTS"},
            {"name": "X", "tvg_id": "X"},
            {"name": "X", "tvg_id": "X", "group": " "},
        ):
            with self.assertRaises(fa.AuraPayloadError):
                fa.validate_payload({"channels": [broken]})

    def test_keeps_an_entry_without_an_epg_id(self):
        # 89 of the 323 upstream entries have no tvg_id; they are still usable.
        channels = fa.validate_payload(
            {"channels": [{"name": "MOJI TV", "tvg_id": "", "group": "INDONESIA"}]}
        )
        self.assertEqual("", channels[0]["tvg_id"])
        self.assertEqual("MOJI TV", channels[0]["name"])

    def test_rejects_an_unknown_group(self):
        with self.assertRaises(fa.AuraPayloadError):
            fa.validate_payload({"channels": [aura_entry("X", "CINEMA")]})

    def test_rejects_an_empty_channel_list(self):
        with self.assertRaises(fa.AuraPayloadError):
            fa.validate_payload({"channels": []})

    def test_parse_payload_reports_broken_json(self):
        with self.assertRaises(fa.AuraPayloadError):
            fa.parse_payload(b"{not json")

    def test_canonical_bytes_are_stable_and_round_trip(self):
        payload = {
            "channels": [aura_entry("B", "KIDS"), aura_entry("A", "SPORTS")]
        }
        first = fa.canonical_bytes(payload)
        second = fa.canonical_bytes(json.loads(first.decode("utf-8")))
        self.assertEqual(first, second)
        self.assertTrue(first.endswith(b"\n"))
        # The saved file keeps the upstream order instead of sorting it away.
        self.assertLess(first.index(b'"B"'), first.index(b'"A"'))

    def test_sha256_line_names_the_payload(self):
        digest = fa.write_payload(
            {"channels": [aura_entry("A")]}, "/tmp/aura-check/shared"
        )
        path = "/tmp/aura-check/shared/aura_channels.json"
        line_path = "/tmp/aura-check/shared/aura_channels.sha256"
        with open(path, "rb") as handle:
            expected = hashlib.sha256(handle.read()).hexdigest()
        self.assertEqual(expected, digest)
        with open(line_path, encoding="utf-8") as handle:
            line = handle.read()
        self.assertEqual(f"{expected}  aura_channels.json\n", line)


class ShippedAuraDataTest(unittest.TestCase):
    def test_committed_list_keeps_the_documented_size_and_hash(self):
        with open(AURA_DATA, "rb") as handle:
            raw = handle.read()
        payload = json.loads(raw.decode("utf-8"))
        channels = fa.validate_payload(payload)
        self.assertEqual(323, len(channels))
        groups = {}
        for channel in channels:
            groups[channel["group"]] = groups.get(channel["group"], 0) + 1
        self.assertEqual(
            {"SPORTS": 127, "MOVIES": 66, "MALAYSIA": 50, "KIDS": 42, "INDONESIA": 38},
            groups,
        )
        with open(AURA_DATA.replace(".json", ".sha256"), encoding="utf-8") as handle:
            recorded = handle.read().split()[0]
        self.assertEqual(hashlib.sha256(raw).hexdigest(), recorded)


class MatchAuraChannelsTest(unittest.TestCase):
    def test_matches_on_the_normalized_name(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "geo"),
            catalog_channel("id:cartoonito", "Cartoonito", "IT", "ok"),
        ]
        aura = [aura_entry("RCTI", "INDONESIA"), aura_entry("Cartoonito HD", "KIDS")]
        records = ac.match_aura_channels(aura, channels)
        self.assertEqual(["matched", "matched"], [r["status"] for r in records])
        self.assertEqual("id:rcti", records[0]["channelId"])
        self.assertEqual("id:cartoonito", records[1]["channelId"])

    def test_reports_unmatched_names_with_their_group(self):
        channels = [catalog_channel("id:rcti", "RCTI", "ID", "ok")]
        aura = [aura_entry("RCTI", "INDONESIA"), aura_entry("MOJI TV", "INDONESIA")]
        records = ac.match_aura_channels(aura, channels)
        self.assertEqual("unmatched", records[1]["status"])
        self.assertIsNone(records[1]["channelId"])
        self.assertEqual("INDONESIA", records[1]["group"])

    def test_country_group_wins_over_a_healthy_foreign_name_twin(self):
        channels = [
            catalog_channel("id:gtv-mn", "GTV", "MN", "ok", stream_count=2),
            catalog_channel("id:gtv", "GTV", "ID", "geo", stream_count=3),
        ]
        records = ac.match_aura_channels([aura_entry("GTV", "INDONESIA")], channels)
        self.assertEqual("id:gtv", records[0]["channelId"])

    def test_health_breaks_ties_when_no_country_matches_the_group(self):
        channels = [
            catalog_channel("id:axn-id", "AXN", "ID", "geo"),
            catalog_channel("id:axn-br", "AXN", "BR", "ok", stream_count=3),
        ]
        records = ac.match_aura_channels([aura_entry("AXN", "MOVIES")], channels)
        self.assertEqual("id:axn-br", records[0]["channelId"])
        self.assertEqual(2, records[0]["candidateCount"])

    def test_malaysia_group_prefers_the_malaysian_feed(self):
        channels = [
            catalog_channel("id:tv1-bg", "TV 1", "BG", "ok", stream_count=3),
            catalog_channel("id:tv1", "TV1", "MY", "ok", stream_count=2),
        ]
        records = ac.match_aura_channels([aura_entry("TV 1", "MALAYSIA")], channels)
        self.assertEqual("id:tv1", records[0]["channelId"])

    def test_ignores_a_catalog_channel_outside_the_aura_list(self):
        channels = [catalog_channel("id:rcti", "RCTI", "ID", "ok")]
        records = ac.match_aura_channels([aura_entry("RCTI", "INDONESIA")], channels)
        candidate = ac.build_candidate_catalog(records, channels, generated_at="2026-12-26T00:00:00Z")
        ids = [channel["id"] for channel in candidate["channels"]]
        self.assertEqual(["id:rcti"], ids)

    def test_rejects_catalog_channels_not_in_the_aura_list(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "ok"),
            catalog_channel("id:foo", "Foo TV", "US", "ok"),
        ]
        records = ac.match_aura_channels([aura_entry("RCTI", "INDONESIA")], channels)
        candidate = ac.build_candidate_catalog(records, channels, generated_at="2026-12-26T00:00:00Z")
        self.assertNotIn("id:foo", [channel["id"] for channel in candidate["channels"]])
        self.assertNotIn("Foo TV", [channel["name"] for channel in candidate["channels"]])
        self.assertEqual(1, candidate["stats"]["channelCount"])


class CandidateCatalogTest(unittest.TestCase):
    def build(self, aura, channels):
        records = ac.match_aura_channels(aura, channels)
        return ac.build_candidate_catalog(records, channels, generated_at="2026-12-26T00:00:00Z")

    def test_aura_group_is_the_primary_category_and_old_ones_stay_secondary(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "geo", categories=("general", "news")),
        ]
        candidate = self.build([aura_entry("RCTI", "INDONESIA")], channels)
        channel = candidate["channels"][0]
        self.assertEqual("aura-indonesia", channel["categories"][0])
        self.assertEqual(["aura-indonesia", "general", "news"], channel["categories"])

    def test_category_summary_uses_the_aura_group_names(self):
        channels = [catalog_channel("id:rcti", "RCTI", "ID", "geo")]
        candidate = self.build([aura_entry("RCTI", "INDONESIA")], channels)
        names = {item["id"]: item["name"] for item in candidate["stats"]["categories"]}
        self.assertEqual("Indonesia", names["aura-indonesia"])
        for identifier, name in ac.AURA_CATEGORY_NAMES.items():
            self.assertEqual(name, names[identifier] if identifier in names else name)

    def test_duplicate_aura_names_merge_into_one_row(self):
        channels = [catalog_channel("id:amc", "AMC", "US", "ok", stream_count=2)]
        aura = [aura_entry("AMC", "MOVIES"), aura_entry("AMC+", "MOVIES")]
        candidate = self.build(aura, channels)
        self.assertEqual(1, candidate["stats"]["channelCount"])
        self.assertEqual(2, len(candidate["channels"][0]["streams"]))

    def test_one_row_per_normalized_name_and_country(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "geo"),
            catalog_channel("id:rcti-2", "RCTI HD", "ID", "ok"),
        ]
        candidate = self.build([aura_entry("RCTI", "INDONESIA")], channels)
        keys = [(ac.normalize_channel_name(c["name"]), c["country"]) for c in candidate["channels"]]
        self.assertEqual(len(keys), len(set(keys)))

    def test_stats_match_the_channels(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "geo", stream_count=2),
            catalog_channel("id:cartoonito", "Cartoonito", "IT", "ok"),
        ]
        aura = [aura_entry("RCTI", "INDONESIA"), aura_entry("Cartoonito HD", "KIDS")]
        candidate = self.build(aura, channels)
        stats = candidate["stats"]
        self.assertEqual(2, stats["channelCount"])
        self.assertEqual(3, stats["streamCount"])
        # A candidate is not probed yet, so stale ok/geo flags are cleared.
        self.assertEqual(2, stats["unknownChannels"])
        self.assertEqual(0, stats["geoChannels"])
        self.assertEqual({"unknown"}, {c["health"] for c in candidate["channels"]})
        self.assertEqual(2, len(stats["countries"]))
        self.assertEqual("2026-12-26T00:00:00Z", candidate["generatedAt"])

    def test_mapping_summary_counts_totals_and_groups(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "geo"),
            catalog_channel("id:cartoonito", "Cartoonito", "IT", "ok"),
        ]
        aura = [
            aura_entry("RCTI", "INDONESIA"),
            aura_entry("MOJI TV", "INDONESIA"),
            aura_entry("Cartoonito HD", "KIDS"),
            aura_entry("Nicktoons", "KIDS"),
        ]
        records = ac.match_aura_channels(aura, channels)
        summary = ac.summarize(records)
        self.assertEqual(4, summary["totals"]["aura"])
        self.assertEqual(2, summary["totals"]["matched"])
        self.assertEqual(2, summary["totals"]["unmatched"])
        self.assertEqual(
            {"total": 2, "matched": 1, "unmatched": 1},
            {
                "total": summary["byGroup"]["INDONESIA"]["total"],
                "matched": summary["byGroup"]["INDONESIA"]["matched"],
                "unmatched": summary["byGroup"]["INDONESIA"]["unmatched"],
            },
        )
        self.assertEqual(["MOJI TV"], summary["unmatched"]["INDONESIA"])


class ShippedMappingTest(unittest.TestCase):
    """Locks the measured numbers of the 2.3.0 mapping against the real data."""

    def test_mapping_the_shipped_catalog_reproduces_the_measured_numbers(self):
        with open(AURA_DATA, encoding="utf-8") as handle:
            aura = fa.validate_payload(json.load(handle))
        channels = load_asset()
        records = ac.match_aura_channels(aura, channels)
        summary = ac.summarize(records)
        self.assertEqual(323, summary["totals"]["aura"])
        self.assertEqual(189, summary["totals"]["matched"])
        self.assertEqual(134, summary["totals"]["unmatched"])
        self.assertEqual(
            {"SPORTS": 61, "MOVIES": 41, "MALAYSIA": 25, "KIDS": 32, "INDONESIA": 30},
            {
                group: item["matched"]
                for group, item in summary["byGroup"].items()
                if item["matched"]
            },
        )

    def test_every_aura_group_has_a_category_and_a_country_hint(self):
        self.assertEqual(
            ["aura-indonesia", "aura-sports", "aura-movies", "aura-kids", "aura-malaysia"],
            [identifier for identifier, _ in ac.AURA_CATEGORIES],
        )
        self.assertEqual(
            {"INDONESIA": "ID", "MALAYSIA": "MY"}, ac.GROUP_COUNTRIES
        )


class WriteMappingTest(unittest.TestCase):
    def test_writes_report_and_candidate_catalog(self):
        channels = [
            catalog_channel("id:rcti", "RCTI", "ID", "geo"),
            catalog_channel("id:amc", "AMC", "US", "ok"),
        ]
        aura = [aura_entry("RCTI", "INDONESIA"), aura_entry("MOJI TV", "INDONESIA")]
        with tempfile.TemporaryDirectory() as temp:
            report_path = os.path.join(temp, "aura-mapping.json")
            candidate_path = os.path.join(temp, "aura-candidate.json.gz")
            summary = ac.write_outputs(
                aura,
                channels,
                report_path=report_path,
                candidate_path=candidate_path,
                generated_at="2026-12-26T00:00:00Z",
            )
            with open(report_path, encoding="utf-8") as handle:
                report = json.load(handle)
            with open(candidate_path, "rb") as handle:
                candidate = json.loads(gzip.decompress(handle.read()))
        self.assertEqual(1, summary["totals"]["matched"])
        self.assertEqual(summary["totals"], report["totals"])
        self.assertEqual(["MOJI TV"], report["unmatched"]["INDONESIA"])
        self.assertEqual("id:rcti", report["matches"][0]["channelId"])
        self.assertEqual(1, candidate["stats"]["channelCount"])
        self.assertEqual("2026-12-26T00:00:00Z", candidate["generatedAt"])


if __name__ == "__main__":
    unittest.main()
