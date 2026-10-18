package org.dyndns.jkiddo.dmap.chunks.audio.extension;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.ContainerChunk;


@DMAPAnnotation(type = DmapChunkDefinition.aemi)
public class MediaKindListeningItem extends ContainerChunk {

    public MediaKindListeningItem() {
        super("aemi", "com.apple.itunes.media-kind-listing-item");
    }
}
