package org.dyndns.jkiddo.dmcp.chunks.media.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.UByteChunk;


@DMAPAnnotation(type = DmapChunkDefinition.caks)
public class UnknownKs extends UByteChunk {

    public UnknownKs() {
        this(0);
    }

    public UnknownKs(int value) {
        super("caks", "unknown.ss", value);
    }

}
