package org.dyndns.jkiddo.dmap.chunks.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.StringChunk;


@DMAPAnnotation(type = DmapChunkDefinition.assa)
public class SortArtist extends StringChunk {

    public SortArtist() {
        this("");
    }

    public SortArtist(String value) {
        super("assa", "daap.sortartist", value);
    }
}
