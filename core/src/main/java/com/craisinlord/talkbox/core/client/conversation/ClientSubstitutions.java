package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.markup.SubstitutionResolver;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.function.Supplier;

final class ClientSubstitutions implements SubstitutionResolver {
    static final String PLAYER = "player";
    static final String NPC = "npc";
    static final String VAR = "var";
    static final String DEFAULT_ATTRIBUTE = "default";

    private final Supplier<String> playerName;
    private final String npcName;

    ClientSubstitutions(Supplier<String> playerName, String npcName) {
        this.playerName = playerName;
        this.npcName = npcName;
    }

    @Override
    public String resolve(StyledText.Event event) {
        String tag = event.tag();
        if (PLAYER.equals(tag)) {
            String name = playerName.get();
            return name == null || name.isEmpty() ? null : name;
        }
        if (NPC.equals(tag)) {
            return npcName == null || npcName.isEmpty() ? null : npcName;
        }
        if (VAR.equals(tag)) {
            return event.attributes().get(DEFAULT_ATTRIBUTE);
        }
        return null;
    }
}
