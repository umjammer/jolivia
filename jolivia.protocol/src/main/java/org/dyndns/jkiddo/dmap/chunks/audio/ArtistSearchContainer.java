package org.dyndns.jkiddo.dmap.chunks.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.ContainerChunk;


@DMAPAnnotation(type = DmapChunkDefinition.agar)
public class ArtistSearchContainer extends ContainerChunk {

    public ArtistSearchContainer() {
        super("agar", "unknown.ar");
    }
}
