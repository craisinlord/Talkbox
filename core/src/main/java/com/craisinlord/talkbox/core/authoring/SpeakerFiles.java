package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

public final class SpeakerFiles {
    public static final Set<TbId> BUILT_IN = Set.of(TbId.talkbox("narrator"), TbId.talkbox("player"), TbId.talkbox("voice_bright"), TbId.talkbox("voice_deep"),
            TbId.talkbox("voice_warm"));

    private SpeakerFiles() {}

    public static Set<TbId> inPack(Path pack) {
        return AssetFiles.ids(pack, AssetFiles.SPEAKERS);
    }

    public static Set<TbId> inPacksFolder(Path folder) {
        Set<TbId> found = new TreeSet<>();
        AssetFiles.packsIn(folder).forEach(pack -> found.addAll(inPack(pack)));
        return found;
    }
}
