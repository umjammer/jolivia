package org.dyndns.jkiddo.dmap.chunks.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.UIntChunk;


@DMAPAnnotation(type = DmapChunkDefinition.agac)
public class GroupAlbumCount extends UIntChunk {

    public GroupAlbumCount() {
        this(0);
    }

    public GroupAlbumCount(int value) {
        super("agac", "daap.groupalbumcount", value);
    }
}
