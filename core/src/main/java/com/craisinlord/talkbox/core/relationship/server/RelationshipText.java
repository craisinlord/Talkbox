package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.Set;

public final class RelationshipText {
    public static final String AFFINITY = "affinity";
    public static final String AFFINITY_TIER = "affinity_tier";
    public static final String REPUTATION = "reputation";
    public static final String REPUTATION_TIER = "reputation_tier";
    public static final Set<String> TAGS = Set.of(AFFINITY, AFFINITY_TIER, REPUTATION, REPUTATION_TIER);

    private RelationshipText() {}

    public static Localized resolve(StyledText.Event event, EvalContext ctx) {
        String tag = event.tag();
        if (!TAGS.contains(tag)) {
            return null;
        }
        RelationshipView view = ctx.relationships();
        switch (tag) {
            case AFFINITY: {
                TbId npc = npc(event.value(), ctx);
                return Localized.plain(npc == null ? "" : number(view.affinity(npc)));
            }
            case AFFINITY_TIER: {
                TbId npc = npc(event.value(), ctx);
                return npc == null ? Localized.EMPTY : view.tier(npc).map(Tier::localizedName).orElse(Localized.EMPTY);
            }
            case REPUTATION: {
                TbId faction = id(event.value(), ctx);
                return Localized.plain(faction == null ? "" : number(view.reputation(faction)));
            }
            default: {
                TbId faction = id(event.value(), ctx);
                return faction == null ? Localized.EMPTY : view.reputationTier(faction).map(Tier::localizedName).orElse(Localized.EMPTY);
            }
        }
    }

    public static String number(double value) {
        return Long.toString(Math.round(value));
    }

    private static TbId npc(String value, EvalContext ctx) {
        if (value == null || value.isBlank()) {
            return ctx.npcId().orElse(null);
        }
        return id(value, ctx);
    }

    private static TbId id(String value, EvalContext ctx) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String namespace = ctx.dialogueId().map(TbId::namespace).orElse(TbId.DEFAULT_NAMESPACE);
        return TbId.tryParse(value.trim(), namespace);
    }
}
