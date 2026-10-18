package org.dyndns.jkiddo.dmcp.chunks.media.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.ContainerChunk;


@DMAPAnnotation(type = DmapChunkDefinition.caci)
public class DataControlInt extends ContainerChunk {

    public DataControlInt() {
        super("caci", "dacp.controlint");
    }
}
