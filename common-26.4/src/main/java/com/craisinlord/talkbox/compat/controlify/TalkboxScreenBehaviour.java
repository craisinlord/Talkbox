package com.craisinlord.talkbox.compat.controlify;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.input.ControllerScreen;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.screenop.ScreenBehaviour;
import dev.isxander.controlify.api.screenop.ScreenContext;
import dev.isxander.controlify.api.screenop.VirtualMouseMode;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.gui.screens.Screen;

final class TalkboxScreenBehaviour<T extends Screen & ControllerScreen> implements ScreenBehaviour {
    private final ScreenContext<?> context;
    private final T screen;
    private final Set<ControllerAction> down = EnumSet.noneOf(ControllerAction.class);

    TalkboxScreenBehaviour(ScreenContext<?> context, T screen) {
        this.context = context;
        this.screen = screen;
    }

    @Override
    public void onScreenActiveChanged(boolean active) {
        down.clear();
        if (!active) {
            return;
        }
        context.virtualMouse().setMode(VirtualMouseMode.DISABLED);
        Controller controller = ControlifyApi.get().getCurrentController().orElse(null);
        for (ControllerAction action : ControllerAction.values()) {
            if (action.screenOnly() && active(action, controller)) {
                down.add(action);
            }
        }
    }

    @Override
    public void handleNavigation(Controller controller, Runnable original) {
        original(original);
    }

    @Override
    public void handleInteraction(Controller controller, Runnable original) {
        original(original);
    }

    private void original(Runnable original) {
        ControlContext control = screen.controlContext();
        if (control.usesDefaultNavigation()) {
            original.run();
        }
    }

    @Override
    public void update(float delta, Runnable original) {
        original.run();
        Controller controller = ControlifyApi.get().getCurrentController().orElse(null);
        if (controller == null || TalkboxClient.currentScreen() != screen) {
            return;
        }
        for (ControllerAction action : ControllerAction.values()) {
            if (action.screenOnly()) {
                if (active(action, controller)) {
                    if (down.add(action)) {
                        screen.onControl(action, true);
                    }
                } else if (down.remove(action)) {
                    screen.onControl(action, false);
                }
                if (TalkboxClient.currentScreen() != screen) {
                    return;
                }
            }
        }
    }

    private static boolean active(ControllerAction action, Controller controller) {
        boolean pressed = TalkboxControlify.pressed(action, controller);
        return pressed || TalkboxControlify.held(action, controller);
    }
}
