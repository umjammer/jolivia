package org.dyndns.jkiddo.dmcp.chunks.media.audio;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.BooleanChunk;


@DMAPAnnotation(type = DmapChunkDefinition.caip)
public class UnknownIP extends BooleanChunk {

    public UnknownIP() {
        this(false);
    }

    public UnknownIP(boolean value) {
        super("caip", "com.apple.itunes.unknown-ip", value);
    }
}
