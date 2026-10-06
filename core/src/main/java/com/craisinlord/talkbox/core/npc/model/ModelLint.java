package com.craisinlord.talkbox.core.npc.model;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.lint.LintSink;
import java.util.List;
import java.util.Objects;

public final class ModelLint {
    private static final TbId TALKBOX_NPC = TbId.talkbox("npc");

    private ModelLint() {}

    public static void check(NpcDefinition npc, LintSink sink) {
        NpcDefinition.Appearance base = npc.appearance();
        if (base.model() != null && disguised(base)) {
            sink.info("appearance.model", fallback(base));
        }
        List<NpcDefinition.Variant> variants = npc.variants();
        boolean anyModel = base.model() != null;
        for (int i = 0; i < variants.size(); i++) {
            NpcDefinition.Appearance look = variants.get(i).appearance();
            if (look == null) {
                continue;
            }
            anyModel |= look.model() != null;
            checkVariant(base, look, "variants[" + i + "].appearance", sink);
        }
        if (anyModel && npc.autoBind() != null && !TALKBOX_NPC.equals(npc.autoBind().entityType())) {
            sink.warning("appearance.model", "Models only show on talkbox:npc, and this NPC is auto-bound to " + npc.autoBind().entityType());
        }
    }

    private static void checkVariant(NpcDefinition.Appearance base, NpcDefinition.Appearance look, String location, LintSink sink) {
        if (look.model() == null || !disguised(look)) {
            return;
        }
        boolean sameModel = look.model().equals(base.model());
        if (sameModel && !Objects.equals(look.entityType(), base.entityType())) {
            sink.warning(location + ".entity_type", "The NPC's model " + look.model() + " is drawn instead; add \"model\": \"none\" to this variant");
        } else if (!sameModel) {
            sink.info(location + ".model", fallback(look));
        }
    }

    private static boolean disguised(NpcDefinition.Appearance look) {
        return look.entityType() != null && !TALKBOX_NPC.equals(look.entityType());
    }

    private static String fallback(NpcDefinition.Appearance look) {
        return "The model " + look.model() + " is drawn; the disguise " + look.entityType() + " only shows when the model cannot be drawn";
    }
}
