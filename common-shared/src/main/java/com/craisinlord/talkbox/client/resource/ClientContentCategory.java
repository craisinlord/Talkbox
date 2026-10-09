package com.craisinlord.talkbox.client.resource;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.model.NpcModelParser;

public enum ClientContentCategory {
    SPEAKERS("talkbox/speakers"),
    THEMES("talkbox/themes"),
    FONTS("font"),
    CAMERAS("talkbox/cameras"),
    GESTURES("talkbox/gestures"),
    EMOTES("talkbox/emotes"),
    ANIMATIONS("talkbox/animations"),
    MODELS("talkbox/models");

    private final String directory;

    ClientContentCategory(String directory) {
        this.directory = directory;
    }

    public String directory() {
        return directory;
    }

    public boolean reads(String idPath) {
        return this != MODELS || NpcModelParser.isDefinition(TbId.talkbox(idPath));
    }
}
