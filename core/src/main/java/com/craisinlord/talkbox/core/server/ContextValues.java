package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.addon.AddonText;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.markup.ValueResolver;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.relationship.server.RelationshipText;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.text.ValueText;
import java.util.function.Supplier;

public final class ContextValues {
    private ContextValues() {}

    public static ValueResolver of(EvalContext ctx, Supplier<String> playerName, Supplier<Localized> npcName) {
        return event -> resolve(event, ctx, playerName, npcName);
    }

    private static Localized resolve(StyledText.Event event, EvalContext ctx, Supplier<String> playerName, Supplier<Localized> npcName) {
        switch (event.tag()) {
            case ValueTags.PLAYER: {
                String name = playerName.get();
                return name == null || name.isEmpty() ? null : Localized.plain(name);
            }
            case ValueTags.NPC: {
                Localized name = npcName.get();
                return name == null || name.text().isEmpty() ? null : name;
            }
            case ValueTags.VAR:
                return variable(event.value(), ctx);
            default:
                String text = AddonText.replace(event, ctx);
                return text != null ? Localized.plain(text) : RelationshipText.resolve(event, ctx);
        }
    }

    private static Localized variable(String name, EvalContext ctx) {
        if (name == null) {
            return null;
        }
        try {
            VariableRef ref = VariableRef.parse(name, VariableScope.PLAYER);
            return ctx.variables().find(ref).map(value -> ValueText.of(value)).map(Localized::plain).orElse(null);
        } catch (RuntimeException e) {
            return null;
        }
    }
}
