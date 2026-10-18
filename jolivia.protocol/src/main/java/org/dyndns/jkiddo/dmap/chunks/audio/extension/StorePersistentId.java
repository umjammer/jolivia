package org.dyndns.jkiddo.dmap.chunks.audio.extension;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.ULongChunk;


@DMAPAnnotation(type = DmapChunkDefinition.aeSE)
public class StorePersistentId extends ULongChunk {

    public StorePersistentId() {
        this(0);
    }

    public StorePersistentId(int b) {
        super("aeSE", "com.apple.itunes.store-pers-id", b);
    }
}
