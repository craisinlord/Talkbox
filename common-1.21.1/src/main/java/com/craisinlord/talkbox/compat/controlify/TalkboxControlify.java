package com.craisinlord.talkbox.compat.controlify;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.TalkboxClientState;
import com.craisinlord.talkbox.client.input.ControllerSupport;
import com.craisinlord.talkbox.client.screen.ConversationScreen;
import com.craisinlord.talkbox.client.screen.JournalScreen;
import com.craisinlord.talkbox.client.screen.Labels;
import com.craisinlord.talkbox.client.screen.SettingsScreen;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.mc.McIds;
import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.bind.ControlifyBindApi;
import dev.isxander.controlify.api.bind.InputBinding;
import dev.isxander.controlify.api.bind.InputBindingBuilder;
import dev.isxander.controlify.api.bind.InputBindingSupplier;
import dev.isxander.controlify.api.entrypoint.ControlifyEntrypoint;
import dev.isxander.controlify.api.entrypoint.InitContext;
import dev.isxander.controlify.api.entrypoint.PreInitContext;
import dev.isxander.controlify.api.event.ControlifyEvents;
import dev.isxander.controlify.bindings.BindContext;
import dev.isxander.controlify.bindings.input.ButtonInput;
import dev.isxander.controlify.bindings.input.EmptyInput;
import dev.isxander.controlify.bindings.input.Input;
import dev.isxander.controlify.controller.ControllerEntity;
import dev.isxander.controlify.controller.input.GamepadInputs;
import dev.isxander.controlify.screenop.ScreenProcessorProvider;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

public final class TalkboxControlify implements ControlifyEntrypoint {
    private static final Map<ControllerAction, InputBindingSupplier> BINDINGS = new EnumMap<>(ControllerAction.class);
    private static boolean registered;

    @Override
    public void onControlifyPreInit(PreInitContext context) {
        register(context.bindings());
    }

    @Override
    public void onControllersDiscovered(ControlifyApi controlify) {
    }

    @Override
    public void onControlifyInit(InitContext context) {
    }

    private static synchronized void register(ControlifyBindApi api) {
        if (registered) {
            return;
        }
        registered = true;
        Component category = Component.translatableWithFallback("talkbox.controller.category", "Talkbox");
        for (ControllerAction action : ControllerAction.values()) {
            BINDINGS.put(action, api.registerBinding(builder -> configure(builder, action, category)));
        }
        ScreenProcessorProvider.registerProvider(ConversationScreen.class, TalkboxScreenProcessor::new);
        ScreenProcessorProvider.registerProvider(JournalScreen.class, TalkboxScreenProcessor::new);
        ScreenProcessorProvider.registerProvider(SettingsScreen.class, TalkboxScreenProcessor::new);
        ControlifyEvents.ACTIVE_CONTROLLER_TICKED.register(event -> onTick(event.controller()));
        ControllerSupport.install(new Glyphs());
        LoggerFactory.getLogger("Talkbox").info("Talkbox Controlify integration enabled");
    }

    private static InputBindingBuilder configure(InputBindingBuilder builder, ControllerAction action, Component category) {
        builder.id(McIds.talkbox(action.id()))
                .name(Labels.of(action.bindingName()))
                .category(category)
                .defaultInput(defaultInput(action));
        if (action == ControllerAction.ADVANCE || action == ControllerAction.SECONDARY) {
            builder.allowedContexts(BindContext.REGULAR_SCREEN, BindContext.IN_GAME);
        } else {
            builder.allowedContexts(action.screenOnly() ? BindContext.REGULAR_SCREEN : BindContext.IN_GAME);
        }
        return builder;
    }

    private static Input defaultInput(ControllerAction action) {
        return switch (action) {
            case ADVANCE -> new ButtonInput(GamepadInputs.SOUTH_BUTTON);
            case BACK -> new ButtonInput(GamepadInputs.EAST_BUTTON);
            case BACKLOG -> new ButtonInput(GamepadInputs.WEST_BUTTON);
            case SECONDARY -> new ButtonInput(GamepadInputs.NORTH_BUTTON);
            case UP -> new ButtonInput(GamepadInputs.DPAD_UP_BUTTON);
            case DOWN -> new ButtonInput(GamepadInputs.DPAD_DOWN_BUTTON);
            case LEFT -> new ButtonInput(GamepadInputs.DPAD_LEFT_BUTTON);
            case RIGHT -> new ButtonInput(GamepadInputs.DPAD_RIGHT_BUTTON);
            case TAB_PREVIOUS -> new ButtonInput(GamepadInputs.LEFT_SHOULDER_BUTTON);
            case TAB_NEXT -> new ButtonInput(GamepadInputs.RIGHT_SHOULDER_BUTTON);
            case JOURNAL -> EmptyInput.INSTANCE;
        };
    }

    static InputBinding binding(ControllerAction action, ControllerEntity controller) {
        InputBindingSupplier supplier = BINDINGS.get(action);
        return supplier == null || controller == null ? null : supplier.onOrNull(controller);
    }

    static boolean justPressed(ControllerAction action, ControllerEntity controller) {
        InputBinding binding = binding(action, controller);
        return binding != null && binding.justPressed();
    }

    static boolean justReleased(ControllerAction action, ControllerEntity controller) {
        InputBinding binding = binding(action, controller);
        return binding != null && binding.justReleased();
    }

    private static void onTick(ControllerEntity controller) {
        TalkboxClientState state = TalkboxClient.state();
        if (state == null) {
            return;
        }
        boolean cinematic = state.controller().cinematic().isActive();
        InputBinding secondary = binding(ControllerAction.SECONDARY, controller);
        state.setControllerSkipHeld(cinematic && secondary != null && secondary.digitalNow());
        if (TalkboxClient.currentScreen() != null) {
            return;
        }
        if (justPressed(ControllerAction.JOURNAL, controller)) {
            state.ui().openJournal();
            return;
        }
        if (cinematic && justPressed(ControllerAction.ADVANCE, controller)) {
            state.controller().advanceOrSkip();
        }
    }

    private static final class Glyphs implements ControllerSupport.Provider {
        @Override
        public boolean active() {
            ControlifyApi api = ControlifyApi.get();
            return api.currentInputMode().isController() && api.getCurrentController().isPresent();
        }

        @Override
        public Component glyph(ControllerAction action) {
            InputBindingSupplier supplier = BINDINGS.get(action);
            return supplier == null ? Component.empty() : supplier.inputGlyph();
        }
    }
}
