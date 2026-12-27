package org.dyndns.jkiddo.sound;

import java.net.URI;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.model.MediaItem;
import org.dyndns.jkiddo.logic.interfaces.IMusicStoreReader;


/**
 * The files are a second of sine waves, left: 440Hz, amplitude 0.4, right: 660Hz, amplitude 0.3.
 */
public class TestMusicStoreReader implements IMusicStoreReader {

    private static MediaItem song(String title, String artist, String file) {
        MediaItem item = new MediaItem();
        item.setItemName(title);
        item.setSongArtist(artist);
        item.setExternalIdentifer(file);
        return item;
    }

    @Override
    public Collection<MediaItem> readTunes() {
        return List.of(song("Sine AAC", "Alice", "fragmented.m4a"),
                       song("Broken", "Bob", "missing.mp3"),
                       song("Sine MP3", "Bob", "48000.mp3"));
    }

    @Override
    public void readTunesMemoryOptimized(Listing listing, Map<Long, String> map) {
        throw new UnsupportedOperationException();
    }

    @Override
    public URI getTune(String tuneIdentifier) {
        return URI.create("file://" + System.getProperty("user.dir") + "/src/test/resources/audio/" + tuneIdentifier);
    }
}
