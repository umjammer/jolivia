package org.dyndns.jkiddo.logic.desk;

import java.util.Arrays;
import java.util.ServiceLoader;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.logic.interfaces.StoreReaders;
import org.dyndns.jkiddo.sound.JoliviaMixer;
import org.dyndns.jkiddo.sound.JoliviaTargetDataLine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;


class StoreReadersTest {

    @AfterEach
    void clear() {
        System.clearProperty(StoreReaders.MUSIC);
        System.clearProperty(StoreReaders.IMAGE);
    }

    @Test
    void select() {
        // not instantiated, it needs Chrome
        assertEquals(YouTubeMusicStoreReader.class, ServiceLoader.load(IMusicStoreReader.class).stream().findFirst().orElseThrow().type());

        System.setProperty(StoreReaders.MUSIC, "DeskMusicStoreReader");
        assertInstanceOf(DeskMusicStoreReader.class, StoreReaders.music());
        System.setProperty(StoreReaders.MUSIC, DeskMusicStoreReader.class.getName());
        assertInstanceOf(DeskMusicStoreReader.class, StoreReaders.music());
        assertInstanceOf(DeskImageStoreReader.class, StoreReaders.image());
    }

    /** @return max amplitude of the first seconds */
    private static int capture(int seconds) throws Exception {
        AudioFormat format = new AudioFormat(44100, 16, 2, true, true);
        Mixer.Info mixer = Arrays.stream(AudioSystem.getMixerInfo()).filter(i -> i.getName().equals(JoliviaMixer.NAME)).findFirst().orElseThrow();
        try (TargetDataLine line = AudioSystem.getTargetDataLine(format, mixer)) {
            line.open(format);
            line.start();
            byte[] buffer = new byte[44100 * 4 * seconds];
            int length = line.read(buffer, 0, buffer.length);
            System.err.println("captured: " + length);
            assertTrue(length > 0);
            int max = 0;
            for (int i = 0; i < length; i += 2)
                max = Math.max(max, Math.abs(buffer[i] << 8 | buffer[i + 1] & 0xff));
            return max;
        }
    }

    @Test
    void captureDesk() throws Exception {
        System.setProperty(StoreReaders.MUSIC, "DeskMusicStoreReader");
        System.setProperty(JoliviaTargetDataLine.SONG, "tone");
        try {
            assertTrue(capture(1) > 1000);
        } finally {
            System.clearProperty(JoliviaTargetDataLine.SONG);
        }
    }

    /** needs Chrome logged in to music.youtube.com. run this alone, the mixer keeps the first reader */
    @Test
    @EnabledIfSystemProperty(named = "ytmusic.test", matches = "true")
    void captureYouTube() throws Exception {
        System.setProperty(StoreReaders.MUSIC, "YouTubeMusicStoreReader");
        assertTrue(capture(20) > 1000);
    }
}
