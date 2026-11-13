package com.craisinlord.talkbox.mc.criterion;

import com.craisinlord.talkbox.core.criterion.CriterionEvent;
import com.craisinlord.talkbox.core.criterion.CriterionType;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;

public final class TalkboxCriteria {
    private static final Map<CriterionType, TalkboxCriterionTrigger> TRIGGERS = new EnumMap<>(CriterionType.class);

    private TalkboxCriteria() {}

    public static synchronized TalkboxCriterionTrigger trigger(CriterionType type) {
        return TRIGGERS.computeIfAbsent(type, TalkboxCriterionTrigger::new);
    }

    public static void forEach(BiConsumer<String, Supplier<TalkboxCriterionTrigger>> registrar) {
        for (CriterionType type : CriterionType.values()) {
            registrar.accept(type.path(), () -> trigger(type));
        }
    }

    public static void fire(ServerPlayer player, CriterionEvent event) {
        trigger(event.type()).fire(player, event);
    }
}
