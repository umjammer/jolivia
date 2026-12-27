package org.dyndns.jkiddo.sound;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashSet;
import java.util.List;

import javax.sound.sampled.Control;

import org.dyndns.jkiddo.dmp.model.MediaItem;


/**
 * The song list of a {@link JoliviaTargetDataLine}.
 */
public class SongListControl extends Control {

    private final JoliviaTargetDataLine line;

    SongListControl(JoliviaTargetDataLine line) {
        super(SongListControlType.SONG_LIST);
        this.line = line;
    }

    /**
     * Gets all songs of the library, waits until those are loaded.
     *
     * @return unmodifiable
     * @throws UncheckedIOException the library could not be loaded
     */
    public List<MediaItem> getItems() {
        try {
            return line.library();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** @return unmodifiable, empty when no song is selected */
    public List<MediaItem> getSelectedItems() {
        return line.getSelected();
    }

    /**
     * Selects the songs to be played, in this order. When the line is running, it switches to them immediately.
     *
     * @param songs taken from {@link #getItems()}, empty to clear the selection
     * @throws IllegalArgumentException a song is not in the list
     */
    public void setSelectedItems(List<MediaItem> songs) {
        if (!songs.isEmpty() && !new HashSet<>(getItems()).containsAll(songs))
            throw new IllegalArgumentException("not in the song list");
        line.select(songs);
    }
}
