package org.dyndns.jkiddo.logic.desk;

import java.net.URI;

import org.dyndns.jkiddo.dmp.util.DmapUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;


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
