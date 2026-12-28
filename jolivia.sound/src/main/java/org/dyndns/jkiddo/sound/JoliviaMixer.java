package org.dyndns.jkiddo.sound;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Control;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Line;
import javax.sound.sampled.LineListener;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;
import org.dyndns.jkiddo.logic.interfaces.StoreReaders;


/**
 * A music source, has only {@link JoliviaTargetDataLine}s. A mixer has a reader, so choose a source by choosing a mixer.
 */
public class JoliviaMixer implements Mixer {

    /** name of the mixer which has the reader selected by the system property {@value StoreReaders#MUSIC} */
    public static final String NAME = "Jolivia";

    private static final DataLine.Info LINE_INFO = new DataLine.Info(TargetDataLine.class, new AudioFormat[] {
            format(1, false), format(2, false), format(1, true), format(2, true)
    }, AudioSystem.NOT_SPECIFIED, AudioSystem.NOT_SPECIFIED);

    private final Info info;
    private final List<JoliviaTargetDataLine> openLines = new CopyOnWriteArrayList<>();

    /** shared by the lines, loading a library may take minutes */
    private IMusicStoreReader reader;

    /** guards the library, the first line loads it and others wait */
    private final Object libraryLock = new Object();
    /** shared too, so a song is the same object for every line */
    private List<MediaItem> library;

    /** the reader is instantiated when a line is opened first */
    JoliviaMixer() {
        info = info(NAME);
    }

    /**
     * For mixer providers which have their own music sources.
     *
     * @param name of the mixer
     */
    public JoliviaMixer(String name, IMusicStoreReader reader) {
        this.info = info(name);
        this.reader = Objects.requireNonNull(reader);
    }

    private static Info info(String name) {
        return new Info(name, "jolivia", "plays songs of a music store reader", "0.0.2") {};
    }

    /** any sample rate */
    private static AudioFormat format(int channels, boolean bigEndian) {
        return new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, AudioSystem.NOT_SPECIFIED, 16, channels, channels * 2,
                               AudioSystem.NOT_SPECIFIED, bigEndian);
    }

    synchronized IMusicStoreReader reader() {
        if (reader == null)
            reader = StoreReaders.music();
        return reader;
    }

    /** waits until the library is loaded */
    List<MediaItem> library() throws IOException {
        IMusicStoreReader reader = reader();
        synchronized (libraryLock) {
            if (library == null) {
                try {
                    library = List.copyOf(reader.readTunes());
                } catch (Exception e) {
                    throw new IOException("could not load the music library: " + e.getMessage(), e);
                }
            }
            return library;
        }
    }

    void opened(JoliviaTargetDataLine line) {
        openLines.add(line);
    }

    void closed(JoliviaTargetDataLine line) {
        openLines.remove(line);
    }

    @Override
    public Info getMixerInfo() {
        return info;
    }

    @Override
    public Line.Info[] getSourceLineInfo() {
        return new Line.Info[0];
    }

    @Override
    public Line.Info[] getTargetLineInfo() {
        return new Line.Info[] {LINE_INFO};
    }

    @Override
    public Line.Info[] getSourceLineInfo(Line.Info info) {
        return new Line.Info[0];
    }

    @Override
    public Line.Info[] getTargetLineInfo(Line.Info info) {
        return isLineSupported(info) ? getTargetLineInfo() : new Line.Info[0];
    }

    @Override
    public boolean isLineSupported(Line.Info info) {
        return info.matches(LINE_INFO);
    }

    @Override
    public Line getLine(Line.Info info) throws LineUnavailableException {
        if (!isLineSupported(info))
            throw new IllegalArgumentException("line not supported: " + info);
        AudioFormat format = JoliviaTargetDataLine.DEFAULT_FORMAT;
        int bufferSize = AudioSystem.NOT_SPECIFIED;
        if (info instanceof DataLine.Info dataLineInfo) {
            // the last one is the default, same as the mixers of jdk
            AudioFormat[] formats = dataLineInfo.getFormats();
            if (formats.length > 0 && isConcrete(formats[formats.length - 1]))
                format = formats[formats.length - 1];
            bufferSize = dataLineInfo.getMaxBufferSize();
        }
        return new JoliviaTargetDataLine(this, LINE_INFO, format, bufferSize);
    }

    static boolean isConcrete(AudioFormat format) {
        return format.getSampleRate() > 0 && LINE_INFO.isFormatSupported(format);
    }

    @Override
    public int getMaxLines(Line.Info info) {
        return isLineSupported(info) ? AudioSystem.NOT_SPECIFIED : 0;
    }

    @Override
    public Line[] getSourceLines() {
        return new Line[0];
    }

    @Override
    public Line[] getTargetLines() {
        return openLines.toArray(Line[]::new);
    }

    @Override
    public void synchronize(Line[] lines, boolean maintainSync) {
        throw new IllegalArgumentException("synchronization is not supported");
    }

    @Override
    public void unsynchronize(Line[] lines) {
        throw new IllegalArgumentException("synchronization is not supported");
    }

    @Override
    public boolean isSynchronizationSupported(Line[] lines, boolean maintainSync) {
        return false;
    }

    // as a line, the mixer itself has no resource

    @Override
    public Line.Info getLineInfo() {
        return new Line.Info(Mixer.class);
    }

    @Override
    public void open() {
    }

    @Override
    public void close() {
        openLines.forEach(Line::close);
    }

    @Override
    public boolean isOpen() {
        return !openLines.isEmpty();
    }

    @Override
    public Control[] getControls() {
        return new Control[0];
    }

    @Override
    public boolean isControlSupported(Control.Type control) {
        return false;
    }

    @Override
    public Control getControl(Control.Type control) {
        throw new IllegalArgumentException("control not supported: " + control);
    }

    @Override
    public void addLineListener(LineListener listener) {
    }

    @Override
    public void removeLineListener(LineListener listener) {
    }
}
