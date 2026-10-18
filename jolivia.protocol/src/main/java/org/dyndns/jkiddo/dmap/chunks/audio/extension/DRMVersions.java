package org.dyndns.jkiddo.dmap.chunks.audio.extension;

import org.dyndns.jkiddo.dmp.DMAPAnnotation;
import org.dyndns.jkiddo.dmp.IDmapProtocolDefinition.DmapChunkDefinition;
import org.dyndns.jkiddo.dmp.chunks.UIntChunk;


@DMAPAnnotation(type = DmapChunkDefinition.aeDV)
public class DRMVersions extends UIntChunk {

    public DRMVersions() {
        this(0);
    }

    public DRMVersions(int b) {
        super("aeDV", "com.apple.itunes.drm-versions", b);
    }
}
