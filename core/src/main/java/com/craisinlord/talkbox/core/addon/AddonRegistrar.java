package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TalkboxPlugin;
import com.craisinlord.talkbox.core.api.TalkboxRegistrar;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.camera.CameraPreset;
import com.craisinlord.talkbox.core.api.emote.TalkboxEmote;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import com.craisinlord.talkbox.core.api.gesture.TalkboxGesture;
import com.craisinlord.talkbox.core.api.integration.Currency;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestSystem;
import com.craisinlord.talkbox.core.api.logic.ActionParser;
import com.craisinlord.talkbox.core.api.logic.ConditionParser;
import com.craisinlord.talkbox.core.api.logic.ObjectiveParser;
import com.craisinlord.talkbox.core.api.node.NodeTypeParser;
import com.craisinlord.talkbox.core.api.sequence.SequenceStepParser;
import com.craisinlord.talkbox.core.api.text.TextEffectParser;
import com.craisinlord.talkbox.core.api.text.TextTag;
import com.craisinlord.talkbox.core.api.trigger.TriggerTypeParser;
import com.craisinlord.talkbox.core.api.waypoint.WaypointSink;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.integration.ExternalQuests;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.quest.objective.QuestObjectives;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.craisinlord.talkbox.core.trade.currency.CurrencyRegistry;
import java.util.Objects;
import java.util.Set;

public final class AddonRegistrar implements TalkboxRegistrar {
    private static final Set<String> RESERVED = Set.of(TbId.DEFAULT_NAMESPACE, "minecraft");

    private final TalkboxPlugin plugin;
    private final String modId;

    private AddonRegistrar(TalkboxPlugin plugin, String modId) {
        this.plugin = plugin;
        this.modId = modId;
    }

    public static synchronized void install(TalkboxPlugin plugin) {
        Objects.requireNonNull(plugin, "plugin");
        String modId = plugin.modId();
        if (modId == null || !TbId.isValidNamespace(modId) || RESERVED.contains(modId)) {
            throw new IllegalArgumentException("The Talkbox plugin " + plugin.getClass().getName() + " has an invalid mod id '" + modId + "'");
        }
        if (!isOpen()) {
            throw new IllegalStateException("The Talkbox plugin of '" + modId
                    + "' came too late; call TalkboxPlugins.add from the mod's constructor or onInitialize");
        }
        plugin.register(new AddonRegistrar(plugin, modId));
    }

    public static boolean isOpen() {
        return !TalkboxBootstrap.isFrozen();
    }

    private TbId own(TbId id) {
        Objects.requireNonNull(id, "id");
        if (!id.namespace().equals(modId)) {
            throw new IllegalArgumentException("The Talkbox plugin " + plugin.getClass().getName() + " of '" + modId
                    + "' must use its own namespace, but registered " + id);
        }
        return id;
    }

    @Override
    public void condition(TbId id, ConditionParser parser) {
        TalkboxRegistries.CONDITIONS.register(own(id), AddonLogic.condition(id, Objects.requireNonNull(parser, "parser")));
    }

    @Override
    public void action(TbId id, ActionParser parser) {
        TalkboxRegistries.ACTIONS.register(own(id), AddonLogic.action(id, Objects.requireNonNull(parser, "parser")));
    }

    @Override
    public void objective(TbId id, ObjectiveParser parser) {
        QuestObjectives.TYPES.register(own(id), AddonLogic.objective(id, Objects.requireNonNull(parser, "parser")));
    }

    @Override
    public void node(TbId id, NodeTypeParser parser) {
        AddonTypes.NODES.register(own(id), parser);
    }

    @Override
    public void trigger(TbId id, TriggerTypeParser parser) {
        AddonTypes.TRIGGERS.register(own(id), parser);
    }

    @Override
    public void barkTrigger(TbId id, TriggerTypeParser parser) {
        AddonTypes.BARK_TRIGGERS.register(own(id), parser);
    }

    @Override
    public void sequenceStep(TbId id, SequenceStepParser parser) {
        AddonTypes.SEQUENCE_STEPS.register(own(id), parser);
    }

    @Override
    public void waypointSink(TbId id, WaypointSink sink) {
        AddonTypes.WAYPOINT_SINKS.register(own(id), sink);
    }

    @Override
    public void textTag(TbId id, TextTag tag) {
        AddonText.registerTag(own(id), tag);
    }

    @Override
    public void textEffect(TbId id, TextEffectParser parser) {
        AddonText.registerEffect(own(id), parser);
    }

    @Override
    public void cameraPreset(TbId id, CameraPreset preset) {
        AddonTypes.CAMERA_PRESETS.register(own(id), preset);
    }

    @Override
    public void gesture(TbId id, TalkboxGesture gesture) {
        AddonTypes.GESTURES.register(own(id), gesture);
    }

    @Override
    public void emote(TbId id, TalkboxEmote emote) {
        AddonTypes.EMOTES.register(own(id), emote);
    }

    @Override
    public void currency(Currency currency) {
        Objects.requireNonNull(currency, "currency");
        CurrencyRegistry.GLOBAL.register(new AddonCurrency(own(currency.id()), currency));
    }

    @Override
    public void questSystem(ExternalQuestSystem system) {
        ExternalQuests.GLOBAL.register(system);
    }

    @Override
    public void listener(TalkboxListener listener) {
        TalkboxEvents.GLOBAL.register(listener);
    }
}
