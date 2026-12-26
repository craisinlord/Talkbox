package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.ability.NpcAbilities;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.RespawnRule;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.relationship.NpcRelationship;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record NpcDefinition(
        TbId id,
        int format,
        TextSource name,
        TextSource title,
        TextSource unknownName,
        Condition nameKnown,
        TbId speaker,
        TbId dialogue,
        TbId barks,
        Behavior behavior,
        Appearance appearance,
        List<Variant> variants,
        Condition visibleTo,
        AutoBind autoBind,
        BehaviorPlan plan,
        NpcRelationship relationship,
        CombatSpec combat,
        NpcAbilities abilities) {
    public static final int CURRENT_FORMAT = 1;

    public NpcDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        behavior = behavior == null ? Behavior.DEFAULT : behavior;
        appearance = appearance == null ? Appearance.DEFAULT : appearance;
        variants = variants == null ? List.of() : List.copyOf(variants);
        visibleTo = visibleTo == null ? Condition.ALWAYS : visibleTo;
        nameKnown = nameKnown == null ? Condition.ALWAYS : nameKnown;
        plan = plan == null ? BehaviorPlan.from(behavior) : plan;
        relationship = relationship == null ? NpcRelationship.NONE : relationship;
        abilities = abilities == null ? NpcAbilities.NONE : abilities;
    }

    public NpcDefinition(TbId id, int format, TextSource name, TextSource title, TextSource unknownName, Condition nameKnown, TbId speaker,
            TbId dialogue, TbId barks, Behavior behavior, Appearance appearance, List<Variant> variants, Condition visibleTo,
            AutoBind autoBind, BehaviorPlan plan, NpcRelationship relationship, CombatSpec combat) {
        this(id, format, name, title, unknownName, nameKnown, speaker, dialogue, barks, behavior, appearance, variants, visibleTo, autoBind,
                plan, relationship, combat, null);
    }

    public NpcDefinition(TbId id, int format, TextSource name, TextSource title, TextSource unknownName, Condition nameKnown, TbId speaker,
            TbId dialogue, TbId barks, Behavior behavior, Appearance appearance, List<Variant> variants, Condition visibleTo,
            AutoBind autoBind, BehaviorPlan plan, NpcRelationship relationship) {
        this(id, format, name, title, unknownName, nameKnown, speaker, dialogue, barks, behavior, appearance, variants, visibleTo, autoBind,
                plan, relationship, null);
    }

    public boolean fights() {
        return combat != null;
    }

    public NpcDefinition(TbId id, int format, TextSource name, TextSource title, TextSource unknownName, Condition nameKnown, TbId speaker,
            TbId dialogue, TbId barks, Behavior behavior, Appearance appearance, List<Variant> variants, Condition visibleTo,
            AutoBind autoBind) {
        this(id, format, name, title, unknownName, nameKnown, speaker, dialogue, barks, behavior, appearance, variants, visibleTo, autoBind,
                null, null);
    }

    public NpcDefinition(TbId id, int format, TextSource name, TextSource title, TextSource unknownName, Condition nameKnown, TbId speaker,
            TbId dialogue, TbId barks, Behavior behavior, Appearance appearance, List<Variant> variants, Condition visibleTo,
            AutoBind autoBind, BehaviorPlan plan) {
        this(id, format, name, title, unknownName, nameKnown, speaker, dialogue, barks, behavior, appearance, variants, visibleTo, autoBind,
                plan, null);
    }

    public record Behavior(
            boolean invulnerable,
            boolean persistent,
            boolean freezeAiWhileTalking,
            boolean lookAtPlayer,
            double interactionRange,
            String idle,
            double wanderRadius,
            double proximityTriggerRange,
            TbId proximityDialogue,
            double damageMultiplier,
            boolean canDie,
            RespawnRule respawn) {
        public static final Behavior DEFAULT = new Behavior(true, true, true, true, 4.0, "stand", 0, 0, null, 1.0, true, null);
    }

    public record Appearance(
            TbId entityType,
            String skin,
            boolean slimArms,
            String pose,
            Map<String, ItemStackSpec> equipment,
            float scale,
            boolean nameplateVisible,
            boolean showMarker,
            boolean showArmor,
            TbId model,
            VillagerDress villager) {
        public static final Appearance DEFAULT = new Appearance(null, null, false, "stand", Map.of(), 1.0f, true, true, true, null, null);

        public Appearance {
            equipment = equipment == null ? Map.of() : Map.copyOf(equipment);
            scale = scale <= 0 ? 1.0f : scale;
        }
    }

    public record Variant(
            String key,
            Condition when,
            int priority,
            TextSource name,
            TextSource title,
            TbId dialogue,
            Appearance appearance) {
        public Variant {
            Objects.requireNonNull(key, "key");
            when = when == null ? Condition.ALWAYS : when;
        }
    }

    public record AutoBind(TbId entityType, String tag, String name) {}
}
