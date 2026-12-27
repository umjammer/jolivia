package org.dyndns.jkiddo.sound;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.logic.interfaces.StoreReaders;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


@Timeout(value = 30, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class JoliviaTargetDataLineTest {

    static final AudioFormat FORMAT = new AudioFormat(44100, 16, 2, true, false);

    @AfterEach
    void clear() {
        System.clearProperty(JoliviaTargetDataLine.SONG);
        System.clearProperty(StoreReaders.MUSIC);
    }

    static Mixer.Info mixerInfo() {
        return Arrays.stream(AudioSystem.getMixerInfo()).filter(i -> i.getName().equals(JoliviaMixer.NAME)).findFirst().orElseThrow();
    }

    /** as an application does */
    static JoliviaTargetDataLine line(AudioFormat format) throws Exception {
        return (JoliviaTargetDataLine) AudioSystem.getTargetDataLine(format, mixerInfo());
    }

    static SongListControl songList(TargetDataLine line) {
        return (SongListControl) line.getControl(SongListControlType.SONG_LIST);
    }

    static byte[] readAll(TargetDataLine line) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4000];
        int length;
        while ((length = line.read(buffer, 0, buffer.length)) != -1)
            out.write(buffer, 0, length);
        return out.toByteArray();
    }

    /** @return amplitude of the frequency in the half second from the frame */
    static double amplitude(byte[] pcm, int from, int channel, double frequency) {
        ShortBuffer samples = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
        double re = 0;
        double im = 0;
        int length = 22050;
        for (int i = from; i < from + length; i++) {
            double w = 2 * Math.PI * frequency * i / 44100;
            re += samples.get(i * 2 + channel) / 32768. * Math.cos(w);
            im += samples.get(i * 2 + channel) / 32768. * Math.sin(w);
        }
        return 2 * Math.hypot(re, im) / length;
    }

    static void assertSine(byte[] pcm, int from) {
        assertEquals(0.4, amplitude(pcm, from, 0, 440), 0.03);
        assertEquals(0.3, amplitude(pcm, from, 1, 660), 0.03);
        assertEquals(0, amplitude(pcm, from, 0, 660), 0.01);
    }

    @Test
    void playsAllAndSkipsBroken() throws Exception {
        List<LineEvent.Type> events = new ArrayList<>();
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            line.addLineListener(e -> events.add(e.getType()));
            line.open(FORMAT, 10_001);
            assertEquals(10_000, line.getBufferSize());
            line.start();
            byte[] pcm = readAll(line);
            assertEquals(2, pcm.length / 4 / 44100., 0.2);
            assertSine(pcm, 11025);
            assertSine(pcm, 44100 + 11025);
            assertEquals(pcm.length / 4, line.getLongFramePosition());
            assertFalse(line.isRunning());

            // again
            line.start();
            assertEquals(pcm.length, readAll(line).length);
        }
        assertEquals(List.of(LineEvent.Type.OPEN, LineEvent.Type.START, LineEvent.Type.STOP,
                             LineEvent.Type.START, LineEvent.Type.STOP, LineEvent.Type.CLOSE), events);
    }

    @Test
    void selectBySystemProperty() throws Exception {
        System.setProperty(JoliviaTargetDataLine.SONG, "bob mp3");
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            line.open(FORMAT);
            line.start();
            byte[] pcm = readAll(line);
            assertEquals(1, pcm.length / 4 / 44100., 0.1);
            assertSine(pcm, 11025);
        }
    }

    @Test
    void noSuchSong() throws Exception {
        System.setProperty(JoliviaTargetDataLine.SONG, "no such song");
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            line.open(FORMAT);
            line.start();
            assertEquals(0, readAll(line).length);
        }
    }

    @Test
    void switchSongWhileRunning() throws Exception {
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            line.open(FORMAT);
            line.start();
            assertEquals(4000, line.read(new byte[4000], 0, 4000));
            SongListControl songs = songList(line);
            songs.setSelectedItems(List.of(songs.getItems().getFirst()));
            byte[] pcm = readAll(line);
            assertEquals(1, pcm.length / 4 / 44100., 0.1);
            assertSine(pcm, 11025);
        }
    }

    @Test
    void songListControl() throws Exception {
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            assertEquals(0, line.getControls().length, "not open");
            assertThrows(IllegalArgumentException.class, () -> songList(line));
            line.open(FORMAT);
            SongListControl songs = songList(line);
            assertSame(songs, line.getControls()[0]);
            assertEquals(List.of("Sine AAC - Alice", "Broken - Bob", "Sine MP3 - Bob"),
                         songs.getItems().stream().map(Object::toString).toList());
            assertEquals(List.of(), songs.getSelectedItems());
            assertThrows(IllegalArgumentException.class, () -> songs.setSelectedItems(List.of(new MediaItem())));

            // one, and some
            MediaItem song = songs.getItems().getLast();
            for (List<MediaItem> selection : List.of(List.of(song), List.of(song, song, songs.getItems().getFirst()))) {
                songs.setSelectedItems(selection);
                assertEquals(selection, songs.getSelectedItems());
                line.start();
                assertEquals(selection.size(), readAll(line).length / 4 / 44100., 0.3);
            }

            songs.setSelectedItems(List.of());
            line.start();
            assertEquals(2, readAll(line).length / 4 / 44100., 0.2);
        }
    }

    @Test
    void songsAreSharedByLines() throws Exception {
        try (JoliviaTargetDataLine a = line(FORMAT); JoliviaTargetDataLine b = line(FORMAT)) {
            a.open(FORMAT);
            b.open(FORMAT);
            songList(b).setSelectedItems(List.of(songList(a).getItems().getFirst()));
            a.start();
            b.start();
            assertEquals(1, readAll(b).length / 4 / 44100., 0.1);
            assertEquals(2, readAll(a).length / 4 / 44100., 0.2);
        }
    }

    @Test
    void stopAndResume() throws Exception {
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            line.open(FORMAT);
            SongListControl songs = songList(line);
            songs.setSelectedItems(List.of(songs.getItems().getFirst()));
            assertEquals(0, line.read(new byte[4000], 0, 4000), "not started");
            line.start();
            assertEquals(4000, line.read(new byte[4000], 0, 4000));
            line.stop();
            assertEquals(0, line.read(new byte[4000], 0, 4000), "stopped");
            line.start();
            assertEquals(1, (readAll(line).length + 4000) / 4 / 44100., 0.1);
        }
    }

    @Test
    void closeReleasesBlockedRead() throws Exception {
        JoliviaTargetDataLine line = line(FORMAT);
        line.open(FORMAT);
        line.start();
        // more than all songs
        CompletableFuture<Integer> read = CompletableFuture.supplyAsync(() -> {
            byte[] buffer = new byte[4000];
            int length = 0;
            while (length != -1) {
                length = line.read(buffer, 0, buffer.length);
                line.flush();
            }
            return length;
        });
        Thread.sleep(50);
        line.close();
        assertEquals(-1, read.get(5, TimeUnit.SECONDS));
        assertFalse(line.isOpen());
    }

    @Test
    void otherFormats() throws Exception {
        for (AudioFormat format : List.of(new AudioFormat(48000, 16, 2, true, true), new AudioFormat(16000, 16, 1, true, false))) {
            System.setProperty(JoliviaTargetDataLine.SONG, "aac");
            try (JoliviaTargetDataLine line = line(format)) {
                assertTrue(line.getFormat().matches(format));
                line.open();
                line.start();
                assertEquals(1, readAll(line).length / format.getFrameSize() / format.getSampleRate(), 0.1, format.toString());
            }
        }
        assertFalse(AudioSystem.getMixer(mixerInfo()).isLineSupported(
                new DataLine.Info(TargetDataLine.class, new AudioFormat(44100, 24, 2, true, false))));
    }

    @Test
    void writeAsAudioInputStream() throws Exception {
        System.setProperty(JoliviaTargetDataLine.SONG, "aac");
        try (JoliviaTargetDataLine line = line(FORMAT)) {
            line.open(FORMAT);
            line.start();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            // a file format which allows unknown length
            AudioSystem.write(new AudioInputStream(line), AudioFileFormat.Type.AU, out);
            assertEquals(1, out.size() / 4 / 44100., 0.1);
        }
    }

    @Test
    void unknownReader() {
        System.setProperty(StoreReaders.MUSIC, "NoSuchReader");
        IllegalStateException e = assertThrows(IllegalStateException.class, StoreReaders::music);
        assertTrue(e.getMessage().contains("NoSuchReader") && e.getMessage().contains(TestMusicStoreReader.class.getName()), e.getMessage());
        // a new mixer, the reader is shared
        JoliviaTargetDataLine line = new JoliviaTargetDataLine(new JoliviaMixer(), null, FORMAT, 0);
        assertThrows(LineUnavailableException.class, line::open);
        assertFalse(line.isOpen());
    }
}
