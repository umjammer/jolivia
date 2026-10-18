package org.dyndns.jkiddo.dmcp.chunks.media.extension;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.UIntChunk;


@DMAPAnnotation(type = DmapChunkDefinition.ceQI)
public class UnknownceQI extends UIntChunk {

    public UnknownceQI() {
        this(0);
    }

    public UnknownceQI(int i) {
        super("ceQI", "unknown", i);
    }
}
