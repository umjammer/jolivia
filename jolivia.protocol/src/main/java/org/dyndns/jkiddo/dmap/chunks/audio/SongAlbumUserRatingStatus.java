package org.dyndns.jkiddo.dmap.chunks.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.BooleanChunk;


@DMAPAnnotation(type = DmapChunkDefinition.asas)
public class SongAlbumUserRatingStatus extends BooleanChunk {

    public SongAlbumUserRatingStatus() {
        this(false);
    }

    public SongAlbumUserRatingStatus(boolean b) {
        super("asas", "daap.songalbumuserratingstatus", b);
    }
}