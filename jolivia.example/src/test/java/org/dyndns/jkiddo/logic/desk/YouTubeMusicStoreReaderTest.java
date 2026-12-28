package org.dyndns.jkiddo.logic.desk;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.dyndns.jkiddo.dmp.util.DmapUtil;
import org.json.JSONArray;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;


class YouTubeMusicStoreReaderTest {

    @Test
    void testParseDuration() {
        assertEquals(0, YouTubeMusicStoreReader.parseDuration(null));
        assertEquals(65_000, YouTubeMusicStoreReader.parseDuration("1:05"));
        assertEquals(3_723_000, YouTubeMusicStoreReader.parseDuration("1:02:03"));
    }

    @Test
    void testStripDomainHash() {
        assertEquals("abc", YouTubeMusicStoreReader.stripDomainHash("abc"));
        assertEquals("value", YouTubeMusicStoreReader.stripDomainHash("\ufffd".repeat(32) + "value"));
        String plain = "x".repeat(40);
        assertEquals(plain, YouTubeMusicStoreReader.stripDomainHash(plain));
    }

    @Test
    void testReplaceN() {
        assertEquals("https://h/v?mn=1&n=a$1b&sig=x", YouTubePlayerCipher.replaceN("https://h/v?mn=1&n=abc&sig=x", "a$1b"));
        assertEquals("https://h/v?n=z", YouTubePlayerCipher.replaceN("https://h/v?n=abc", "z"));
    }

    @Test
    void testSelectAudioUrl() {
        assertNull(YouTubeMusicStoreReader.selectAudioUrl(null));
        assertEquals("high", YouTubeMusicStoreReader.selectAudioUrl(new JSONArray("""
                [{"url": "video", "mimeType": "video/mp4", "bitrate": 900},
                 {"url": "low", "mimeType": "audio/mp4", "bitrate": 48},
                 {"url": "high", "mimeType": "audio/mp4; codecs=\\"mp4a.40.2\\"", "bitrate": 128},
                 {"url": "webm", "mimeType": "audio/webm", "bitrate": 160}]""")));
    }

    @Test
    void testMatchingBrowseIds() {
        JSONArray artists = new JSONArray("""
                [{"musicResponsiveListItemRenderer": {
                   "flexColumns": [{"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "T-SQUARE"}]}}},
                                   {"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "50 songs"}]}}}],
                   "navigationEndpoint": {"browseEndpoint": {"browseId": "a1"}}}},
                 {"musicResponsiveListItemRenderer": {
                   "flexColumns": [{"musicResponsiveListItemFlexColumnRenderer": {"text": {"runs": [{"text": "Prince"}]}}}],
                   "navigationEndpoint": {"browseEndpoint": {"browseId": "a2"}}}},
                 {"continuationItemRenderer": {}}]""");
        assertEquals(Map.of("a1", ""), YouTubeMusicStoreReader.matchingBrowseIds(artists, Pattern.compile("SQUARE$")));
        assertEquals(Map.of("a1", "", "a2", ""), YouTubeMusicStoreReader.matchingBrowseIds(artists, Pattern.compile("(?i)square|^prince$")));
        assertEquals(Map.of(), YouTubeMusicStoreReader.matchingBrowseIds(artists, Pattern.compile("songs")));

        JSONArray albums = new JSONArray("""
                [{"musicTwoRowItemRenderer": {
                   "title": {"runs": [{"text": "Crystal Ball", "navigationEndpoint": {"browseEndpoint": {"browseId": "b1"}}}]},
                   "subtitle": {"runs": [{"text": "Album"}, {"text": "Prince", "navigationEndpoint": {}}, {"text": "1998"}]},
                   "navigationEndpoint": {"browseEndpoint": {"browseId": "b1"}}}}]""");
        assertEquals(Map.of("b1", "Prince"), YouTubeMusicStoreReader.matchingBrowseIds(albums, Pattern.compile("^Crystal")));
        assertEquals(Map.of(), YouTubeMusicStoreReader.matchingBrowseIds(albums, Pattern.compile("Prince")));
    }

    @Test
    void testWithArtist() {
        var blank = new YouTubeMusicStoreReader.Song("e1", "v1", "t1", "", "Best", 0);
        var filled = new YouTubeMusicStoreReader.Song("e1", "v1", "t1", "x", "Best", 0);
        assertEquals(filled, YouTubeMusicStoreReader.withArtist(blank, "x"));
        assertEquals(filled, YouTubeMusicStoreReader.withArtist(filled, "y"));
    }

    @Test
    void testFilterSongs() {
        var a = new YouTubeMusicStoreReader.Song("e1", "v1", "t1", "x, y", "Best 1", 0);
        var b = new YouTubeMusicStoreReader.Song("e2", "v2", "t2", "x", "Live", 0);
        assertEquals(List.of(a, b), YouTubeMusicStoreReader.filterSongs(List.of(a, b, a), null));
        assertEquals(List.of(a), YouTubeMusicStoreReader.filterSongs(List.of(a, b, a), Pattern.compile("Best")));
    }

    /** needs Chrome logged in to music.youtube.com */
    @Test
    @EnabledIfSystemProperty(named = "ytmusic.test", matches = "true")
    void testUploadedSongs() throws Exception {
        YouTubeMusicStoreReader reader = new YouTubeMusicStoreReader();
        reader.getSongs().stream().limit(10).forEach(System.err::println);
        assertFalse(reader.getSongs().isEmpty());

        URI uri = reader.getTune(reader.getSongs().getFirst().videoId());
        byte[] data = DmapUtil.uriTobuffer(uri);
        System.err.println("downloaded: " + data.length);
        assertEquals("ftyp", new String(data, 4, 4));
    }
}
