package org.dyndns.jkiddo.sound;

import java.io.IOException;
import java.io.InputStream;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Control;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Line;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineListener;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.TargetDataLine;

import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;


/**
 * "Captures" the songs of the {@link IMusicStoreReader} its {@link JoliviaMixer} has.
 * <p>
 * The songs are played one after another. Those are, in order of precedence
 * <ol>
 *  <li>the ones selected by the {@link SongListControl}, available while the line is open</li>
 *  <li>the ones which match the system property {@value #SONG}</li>
 *  <li>all songs of the library</li>
 * </ol>
 * Differences from a microphone:
 * <ul>
 *  <li>data is provided as fast as it is read, it's not paced to the real time. nothing is lost by reading slowly</li>
 *  <li>{@link #read} returns -1 after the last song or when the line is closed, so an {@link AudioInputStream}
 *      made of this line ends</li>
 * </ul>
 */
public class JoliviaTargetDataLine implements TargetDataLine {

    private static final Logger logger = System.getLogger(JoliviaTargetDataLine.class.getName());

    /** system property, words which the title, the artist or the album of a song contain (all of them, ignoring case) */
    public static final String SONG = "jolivia.sound.song";

    static final AudioFormat DEFAULT_FORMAT = new AudioFormat(44100, 16, 2, true, false);

    /** gives up after this number of songs failed in a row, e.g. offline */
    private static final int MAX_FAILURES = 5;

    private final JoliviaMixer mixer;
    private final DataLine.Info info;
    private final List<LineListener> listeners = new CopyOnWriteArrayList<>();
    private final SongListControl songListControl = new SongListControl(this);

    /** guards all below */
    private final Object lock = new Object();
    private AudioFormat format;
    private int bufferSize;
    private IMusicStoreReader reader;
    /** empty: the songs are up to the system property */
    private List<MediaItem> selected = List.of();
    private boolean open;
    private boolean running;
    private Feeder feeder;
    /** incremented when the buffered data is discarded */
    private int flushes;
    private long position;

    JoliviaTargetDataLine(JoliviaMixer mixer, DataLine.Info info, AudioFormat format, int bufferSize) {
        this.mixer = mixer;
        this.info = info;
        this.format = format;
        this.bufferSize = bufferSize(format, bufferSize);
    }

    /** integral number of frames, a second by default */
    private static int bufferSize(AudioFormat format, int bufferSize) {
        int frame = format.getFrameSize();
        return bufferSize < frame ? (int) format.getSampleRate() * frame : bufferSize / frame * frame;
    }

    // songs

    /**
     * Gets all songs of the library, waits until those are loaded.
     *
     * @throws IllegalStateException the line is not open
     */
    List<MediaItem> library() throws IOException {
        synchronized (lock) {
            if (reader == null)
                throw new IllegalStateException("the line is not open");
        }
        return mixer.library();
    }

    /** @return empty when no song is selected */
    List<MediaItem> getSelected() {
        synchronized (lock) {
            return selected;
        }
    }

    /** @param songs empty to clear the selection */
    void select(List<MediaItem> songs) {
        synchronized (lock) {
            selected = List.copyOf(songs);
            discardFeeder();
            if (running)
                startFeeder();
        }
    }

    static List<MediaItem> filter(List<MediaItem> songs, String words) {
        List<String> list = Stream.of(words.toLowerCase(Locale.ROOT).split("\\s+")).filter(w -> !w.isEmpty()).toList();
        return songs.stream().filter(song -> {
            String text = Stream.of(song.getItemName(), song.getSongArtist(), song.getSongAlbum())
                    .filter(Objects::nonNull).collect(Collectors.joining("\n")).toLowerCase(Locale.ROOT);
            return list.stream().allMatch(text::contains);
        }).toList();
    }

    private void startFeeder() {
        feeder = new Feeder(selected, format, bufferSize);
        feeder.start();
    }

    private void discardFeeder() {
        if (feeder != null) {
            feeder.cancelled = true;
            feeder.interrupt();
            feeder = null;
        }
        flushes++;
        lock.notifyAll();
    }

    /** decodes the songs into its ring buffer */
    private class Feeder extends Thread {

        private final List<MediaItem> selected;
        private final AudioFormat format;

        // guarded by lock
        private final byte[] ring;
        private int start;
        private int count;
        private boolean ended;

        private volatile boolean cancelled;

        Feeder(List<MediaItem> selected, AudioFormat format, int bufferSize) {
            super("jolivia-line");
            setDaemon(true);
            this.selected = selected;
            this.format = format;
            this.ring = new byte[bufferSize];
        }

        @Override
        public void run() {
            try {
                List<MediaItem> songs = !selected.isEmpty() ? selected : filter(library(), System.getProperty(SONG, ""));
                if (songs.isEmpty())
                    logger.log(Level.WARNING, "no song to play, " + SONG + ": " + System.getProperty(SONG));
                int failures = 0;
                for (MediaItem song : songs) {
                    if (cancelled)
                        return;
                    try {
                        logger.log(Level.INFO, "playing: " + song);
                        play(song);
                        failures = 0;
                    } catch (Exception e) {
                        if (cancelled)
                            return;
                        logger.log(Level.WARNING, "skip " + song.getItemName() + ": " + e.getMessage(), e);
                        if (++failures == MAX_FAILURES) {
                            logger.log(Level.ERROR, "too many failures, stop playing");
                            return;
                        }
                    }
                }
            } catch (Exception e) {
                if (!cancelled)
                    logger.log(Level.ERROR, e.getMessage(), e);
            } finally {
                synchronized (lock) {
                    ended = true;
                    lock.notifyAll();
                }
            }
        }

        private void play(MediaItem song) throws Exception {
            // decoders need to seek
            Path file = Files.createTempFile("jolivia", null);
            try {
                try (InputStream in = reader.openTune(song.getExternalIdentifer())) {
                    Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
                }
                decode(file);
            } finally {
                Files.deleteIfExists(file);
            }
        }

        private void decode(Path file) throws IOException, InterruptedException {
            try (AudioInputStream pcm = PcmDecoder.decode(file, format)) {
                byte[] buffer = new byte[2048 * format.getFrameSize()];
                int length;
                while (!cancelled && (length = pcm.read(buffer)) != -1)
                    put(buffer, length);
            }
        }

        private void put(byte[] data, int length) throws InterruptedException {
            synchronized (lock) {
                int offset = 0;
                while (offset < length) {
                    while (count == ring.length && !cancelled)
                        lock.wait();
                    if (cancelled)
                        return;
                    int end = (start + count) % ring.length;
                    int n = Math.min(Math.min(length - offset, ring.length - count), ring.length - end);
                    System.arraycopy(data, offset, ring, end, n);
                    count += n;
                    offset += n;
                    lock.notifyAll();
                }
            }
        }

        /** the caller has the lock */
        int take(byte[] b, int offset, int length) {
            int n = Math.min(Math.min(length, count), ring.length - start);
            System.arraycopy(ring, start, b, offset, n);
            start = (start + n) % ring.length;
            count -= n;
            if (n > 0)
                lock.notifyAll();
            return n;
        }

        /** the caller has the lock */
        boolean isExhausted() {
            return ended && count == 0;
        }
    }

    // line

    @Override
    public void open(AudioFormat format, int bufferSize) throws LineUnavailableException {
        if (!JoliviaMixer.isConcrete(format))
            throw new IllegalArgumentException("format not supported: " + format);
        synchronized (lock) {
            if (open)
                throw new IllegalStateException("the line is already open");
            try {
                reader = mixer.reader();
            } catch (IllegalStateException e) {
                throw (LineUnavailableException) new LineUnavailableException(e.getMessage()).initCause(e);
            }
            this.format = format;
            this.bufferSize = bufferSize(format, bufferSize);
            position = 0;
            open = true;
        }
        mixer.opened(this);
        fire(LineEvent.Type.OPEN);
    }

    @Override
    public void open(AudioFormat format) throws LineUnavailableException {
        open(format, AudioSystem.NOT_SPECIFIED);
    }

    @Override
    public void open() throws LineUnavailableException {
        open(getFormat(), getBufferSize());
    }

    @Override
    public void close() {
        stop();
        synchronized (lock) {
            if (!open)
                return;
            open = false;
            discardFeeder();
        }
        mixer.closed(this);
        fire(LineEvent.Type.CLOSE);
    }

    @Override
    public boolean isOpen() {
        synchronized (lock) {
            return open;
        }
    }

    /** starts or resumes. after the last song, starts from the first one again */
    @Override
    public void start() {
        synchronized (lock) {
            if (!open || running)
                return;
            running = true;
            if (feeder == null || feeder.isExhausted())
                startFeeder();
        }
        fire(LineEvent.Type.START);
    }

    /** pauses, the rest of the song is kept */
    @Override
    public void stop() {
        synchronized (lock) {
            if (!running)
                return;
            running = false;
            lock.notifyAll();
        }
        fire(LineEvent.Type.STOP);
    }

    /** @return less than len when the line is stopped, flushed or closed, or -1 at the end of the songs */
    @Override
    public int read(byte[] b, int off, int len) {
        Objects.checkFromIndexSize(off, len, b.length);
        int total = 0;
        boolean finished = false;
        synchronized (lock) {
            if (len % format.getFrameSize() != 0)
                throw new IllegalArgumentException("not an integral number of frames: " + len);
            int flushes = this.flushes;
            while (total < len) {
                if (!open || feeder != null && feeder.isExhausted()) {
                    finished = running;
                    running = false;
                    if (total == 0)
                        total = -1;
                    break;
                }
                if (!running || flushes != this.flushes)
                    break;
                int n = feeder.take(b, off + total, len - total);
                total += n;
                if (n == 0) {
                    try {
                        lock.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
            if (total > 0)
                position += total / format.getFrameSize();
        }
        if (finished)
            fire(LineEvent.Type.STOP);
        return total;
    }

    @Override
    public int available() {
        synchronized (lock) {
            return feeder == null ? 0 : feeder.count;
        }
    }

    /** waits until the buffered data is read by another thread */
    @Override
    public void drain() {
        synchronized (lock) {
            while (running && feeder != null && feeder.count > 0) {
                try {
                    lock.wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    /** discards the buffered data, the song goes on */
    @Override
    public void flush() {
        synchronized (lock) {
            if (feeder != null)
                feeder.count = 0;
            flushes++;
            lock.notifyAll();
        }
    }

    @Override
    public boolean isRunning() {
        synchronized (lock) {
            return running;
        }
    }

    @Override
    public boolean isActive() {
        return isRunning();
    }

    @Override
    public AudioFormat getFormat() {
        synchronized (lock) {
            return format;
        }
    }

    @Override
    public int getBufferSize() {
        synchronized (lock) {
            return bufferSize;
        }
    }

    @Override
    public int getFramePosition() {
        return (int) getLongFramePosition();
    }

    @Override
    public long getLongFramePosition() {
        synchronized (lock) {
            return position;
        }
    }

    @Override
    public long getMicrosecondPosition() {
        synchronized (lock) {
            return (long) (position * 1_000_000. / format.getSampleRate());
        }
    }

    @Override
    public float getLevel() {
        return AudioSystem.NOT_SPECIFIED;
    }

    @Override
    public Line.Info getLineInfo() {
        return info;
    }

    @Override
    public Control[] getControls() {
        return isOpen() ? new Control[] {songListControl} : new Control[0];
    }

    @Override
    public boolean isControlSupported(Control.Type control) {
        return isOpen() && control == SongListControlType.SONG_LIST;
    }

    @Override
    public Control getControl(Control.Type control) {
        if (!isControlSupported(control))
            throw new IllegalArgumentException("control not supported: " + control);
        return songListControl;
    }

    @Override
    public void addLineListener(LineListener listener) {
        listeners.add(listener);
    }

    @Override
    public void removeLineListener(LineListener listener) {
        listeners.remove(listener);
    }

    private void fire(LineEvent.Type type) {
        LineEvent event = new LineEvent(this, type, getLongFramePosition());
        listeners.forEach(l -> l.update(event));
    }
}
