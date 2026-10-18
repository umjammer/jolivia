package org.dyndns.jkiddo.dmap.chunks.audio.extension;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.ULongChunk;


@DMAPAnnotation(type = DmapChunkDefinition.aeCd)
public class CloudID extends ULongChunk {

    public CloudID() {
        this(0);
    }

    public CloudID(int value) {
        super("aeCd", "com.apple.itunes.cloud-id", value);
    }

}
