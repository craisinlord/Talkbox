package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.Objects;
import java.util.Optional;

public record NpcPresentation(
        NpcDefinition npc,
        NpcDefinition.Variant variant,
        TextSource name,
        TextSource title,
        TbId dialogue,
        NpcDefinition.Appearance appearance,
        boolean visible,
        boolean nameKnown) {
    public NpcPresentation {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(name, "name");
        appearance = appearance == null ? npc.appearance() : appearance;
    }

    public static NpcPresentation of(NpcDefinition npc, EvalContext ctx) {
        NpcDefinition.Variant variant = selectVariant(npc, ctx).orElse(null);
        TextSource realName = variant != null && variant.name() != null ? variant.name() : npc.name();
        TextSource title = variant != null && variant.title() != null ? variant.title() : npc.title();
        TbId dialogue = variant != null && variant.dialogue() != null ? variant.dialogue() : npc.dialogue();
        NpcDefinition.Appearance appearance = variant != null && variant.appearance() != null ? variant.appearance() : npc.appearance();
        boolean known = npc.unknownName() == null || Texts.passes(npc.nameKnown(), ctx);
        TextSource shown = known ? realName : npc.unknownName();
        return new NpcPresentation(npc, variant, shown, title, dialogue, appearance, Texts.passes(npc.visibleTo(), ctx, true), known);
    }

    public static Optional<NpcDefinition.Variant> selectVariant(NpcDefinition npc, EvalContext ctx) {
        NpcDefinition.Variant best = null;
        for (NpcDefinition.Variant variant : npc.variants()) {
            if ((best == null || variant.priority() > best.priority()) && Texts.passes(variant.when(), ctx)) {
                best = variant;
            }
        }
        return Optional.ofNullable(best);
    }

    public String plainName() {
        return Texts.plain(name);
    }

    public Localized localizedName() {
        return name.localized();
    }

    public String nameJson() {
        return NpcPresenter.json(name);
    }

    public Optional<String> titleJson() {
        return title == null ? Optional.empty() : Optional.of(NpcPresenter.json(title));
    }

    public Optional<String> variantKey() {
        return variant == null ? Optional.empty() : Optional.of(variant.key());
    }

    public boolean showsMarker() {
        return appearance.showMarker();
    }
}
