package org.dyndns.jkiddo.logic.desk;

import java.net.URI;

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
