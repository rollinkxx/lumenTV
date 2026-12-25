"""Unit tests for health failure classification."""

import unittest

import check_streams as cs


class IndonesiaHostTest(unittest.TestCase):
    def test_known_indonesian_hosts(self):
        self.assertTrue(cs.is_indonesian_host("https://op-group1-swiftservehd-1.dens.tv/h/h10/01.m3u8"))
        self.assertTrue(cs.is_indonesian_host("http://live.cnnindonesia.com/livecnn/master.m3u8"))
        self.assertTrue(cs.is_indonesian_host("https://vcdn2.rctiplus.id/live/eds/rcti/master.m3u8"))
        self.assertTrue(cs.is_indonesian_host("http://202.150.172.59:8080/live/index.m3u8"))

    def test_foreign_host_is_not_indonesian(self):
        self.assertFalse(cs.is_indonesian_host("https://example.com/live.m3u8"))
        self.assertFalse(cs.is_indonesian_host(None))


class ClassifyFailureTest(unittest.TestCase):
    def test_http_403_and_451_are_geo(self):
        self.assertEqual("geo", cs.classify_failure(cs.ProbeFailure("playlist", "x", 403), "https://e/x.m3u8"))
        self.assertEqual("geo", cs.classify_failure(cs.ProbeFailure("segment", "x", 451), "https://e/x.m3u8"))

    def test_http_404_and_410_are_dead(self):
        self.assertEqual("dead", cs.classify_failure(cs.ProbeFailure("playlist", "x", 404), "https://e/x.m3u8"))
        self.assertEqual("dead", cs.classify_failure(cs.ProbeFailure("playlist", "x", 410), "https://e/x.m3u8"))

    def test_transport_on_indonesian_host_is_geo(self):
        failure = cs.ProbeFailure("transport", "timeout", url="https://dens.tv/live.m3u8")
        self.assertEqual("geo", cs.classify_failure(failure, "https://dens.tv/live.m3u8"))

    def test_transport_on_foreign_host_is_dead(self):
        failure = cs.ProbeFailure("transport", "timeout", url="https://example.com/live.m3u8")
        self.assertEqual("dead", cs.classify_failure(failure, "https://example.com/live.m3u8"))

    def test_dns_and_invalid_playlist_are_dead(self):
        self.assertEqual("dead", cs.classify_failure(cs.ProbeFailure("dns", "nxdomain"), "https://dens.tv/x"))
        self.assertEqual("dead", cs.classify_failure(cs.ProbeFailure("playlist", "bukan m3u"), "https://dens.tv/x"))


if __name__ == "__main__":
    unittest.main()
