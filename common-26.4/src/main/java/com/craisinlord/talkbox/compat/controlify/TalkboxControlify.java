package com.craisinlord.talkbox.compat.controlify;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.TalkboxClientState;
import com.craisinlord.talkbox.client.input.ControllerSupport;
import com.craisinlord.talkbox.client.screen.Labels;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.mc.McIds;
import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.ControlifyEntrypoint;
import dev.isxander.controlify.api.action.Action;
import dev.isxander.controlify.api.action.ActionAccessor;
import dev.isxander.controlify.api.action.ActionEvents;
import dev.isxander.controlify.api.action.ActionSpec;
import dev.isxander.controlify.api.action.ActionSpecRegistry;
import dev.isxander.controlify.api.action.BuiltinActionLayers;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.gui.font.ActionGlyphs;
import dev.isxander.controlify.api.screenop.ScreenBehaviourRegistry;
import dev.isxander.controlify.api.screenop.ScreenopEvents;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.LoggerFactory;

public final class TalkboxControlify implements ControlifyEntrypoint {
    private static final Map<ControllerAction, ActionAccessor> ACTIONS = new EnumMap<>(ControllerAction.class);

    @Override
    public void onControlifyInitialize() {
        ActionEvents.REGISTER_ACTIONS.subscribeForever(TalkboxControlify::registerActions);
        ScreenopEvents.REGISTER_SCREEN_BEHAVIOURS.subscribeForever(TalkboxControlify::registerScreens);
        ControllerSupport.install(new Glyphs());
        LoggerFactory.getLogger("Talkbox").info("Talkbox Controlify integration enabled");
    }

    private static void registerActions(ActionSpecRegistry registry) {
        Component category = Component.translatableWithFallback("talkbox.controller.category", "Talkbox");
        for (ControllerAction action : ControllerAction.values()) {
            ActionSpec spec = ActionSpec.builder()
                    .id(McIds.talkbox(action.id()))
                    .name(Labels.of(action.bindingName()))
                    .description(Labels.of(action.bindingName()))
                    .category(category)
                    .layer(layers(action))
                    .build();
            ACTIONS.put(action, registry.register(spec));
        }
    }

    private static Identifier[] layers(ControllerAction action) {
        if (action == ControllerAction.ADVANCE || action == ControllerAction.SECONDARY) {
            return new Identifier[] {BuiltinActionLayers.REGULAR_SCREEN, BuiltinActionLayers.IN_GAME};
        }
        return new Identifier[] {action.screenOnly() ? BuiltinActionLayers.REGULAR_SCREEN : BuiltinActionLayers.IN_GAME};
    }

    private static void registerScreens(ScreenBehaviourRegistry registry) {
        registry.register(com.craisinlord.talkbox.client.screen.ConversationScreen.class,
                context -> new TalkboxScreenBehaviour<>(context, context.screen()));
        registry.register(com.craisinlord.talkbox.client.screen.JournalScreen.class,
                context -> new TalkboxScreenBehaviour<>(context, context.screen()));
        registry.register(com.craisinlord.talkbox.client.screen.SettingsScreen.class,
                context -> new TalkboxScreenBehaviour<>(context, context.screen()));
    }

    static Action action(ControllerAction action, Controller controller) {
        ActionAccessor accessor = ACTIONS.get(action);
        return accessor == null || controller == null ? null : accessor.onOrNull(controller);
    }

    static boolean pressed(ControllerAction action, Controller controller) {
        Action binding = action(action, controller);
        return binding != null && binding.pulse().consumeAllPulses();
    }

    static boolean held(ControllerAction action, Controller controller) {
        Action binding = action(action, controller);
        return binding != null && binding.latch().isLatchActive();
    }

    private static final class Glyphs implements ControllerSupport.Provider {
        @Override
        public boolean active() {
            ControlifyApi api = ControlifyApi.get();
            return api.currentInputMode().isController() && api.getCurrentController().isPresent();
        }

        @Override
        public Component glyph(ControllerAction action) {
            ActionAccessor accessor = ACTIONS.get(action);
            return accessor == null ? Component.empty() : ActionGlyphs.actionWithFallback(accessor, Component.empty());
        }

        @Override
        public void tick() {
            TalkboxClientState state = TalkboxClient.state();
            if (state == null) {
                return;
            }
            Controller controller = ControlifyApi.get().getCurrentController().orElse(null);
            boolean cinematic = state.controller().cinematic().isActive();
            state.setControllerSkipHeld(cinematic && held(ControllerAction.SECONDARY, controller));
            if (controller == null || TalkboxClient.currentScreen() != null) {
                return;
            }
            if (pressed(ControllerAction.JOURNAL, controller)) {
                state.ui().openJournal();
                return;
            }
            if (pressed(ControllerAction.ADVANCE, controller) && cinematic) {
                state.controller().advanceOrSkip();
            }
        }
    }
}
