package org.dyndns.jkiddo.dmcp.chunks.media;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.BooleanChunk;


@DMAPAnnotation(type = DmapChunkDefinition.cmsp)
public class UnknownSP extends BooleanChunk {

    public UnknownSP() {
        this(false);
    }

    public UnknownSP(boolean value) {
        super("cmsp", "unknown-sp", value);
    }
}
