/*
 * Copyright (c) 2013 Jens Kristian Villadsen.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the GNU Public License v3.0
 * which accompanies this distribution, and is available at
 * http://www.gnu.org/licenses/gpl.html
 *
 * Contributors:
 *     Jens Kristian Villadsen - Lead developer, owner and creator
 */

package org.dyndns.jkiddo.logic.interfaces;

import java.io.InputStream;
import java.net.URI;
import java.util.Collection;
import java.util.Map;

import org.dyndns.jkiddo.dmp.chunks.media.Listing;
import org.dyndns.jkiddo.dmp.model.MediaItem;


/**
 * A service provider interface, see {@link StoreReaders}.
 */
public interface IMusicStoreReader {

    /** @return name of the library to be shown to users */
    default String getName() {
        return getClass().getSimpleName();
    }

    Collection<MediaItem> readTunes() throws Exception;

    void readTunesMemoryOptimized(Listing listing, Map<Long, String> map) throws Exception;

    URI getTune(String tuneIdentifier) throws Exception;

    /** Opens the audio file, override this when it's not accessible only by the uri. */
    default InputStream openTune(String tuneIdentifier) throws Exception {
        return getTune(tuneIdentifier).toURL().openStream();
    }

//    interface IMusicItem {
//
//        String getArtist();
//
//        String getAlbum();
//
//        String getTitle();
//
//        long getSize();
//
//        void setArtist(String artist);
//
//        void setAlbum(String album);
//
//        void setTitle(String title);
//
//        void setComposer(String composer);
//
//        void setGenre(String genre);
//
//        void setTrackNumber(int trackNumber);
//
//        void setYear(int Year);
//
//        void setSize(long size);
//
//        long getDuration();
//
//        void setDuration(long value);
//    }
}