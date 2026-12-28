package org.dyndns.jkiddo.sound;

import javax.sound.sampled.Control;


/**
 * The type of {@link SongListControl}.
 */
public class SongListControlType extends Control.Type {

    public static final SongListControlType SONG_LIST = new SongListControlType("SongList");

    protected SongListControlType(String name) {
        super(name);
    }
}
