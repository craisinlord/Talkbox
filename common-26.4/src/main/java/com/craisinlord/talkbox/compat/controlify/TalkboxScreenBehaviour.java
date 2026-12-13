package com.craisinlord.talkbox.compat.controlify;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.input.ControllerScreen;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import dev.isxander.controlify.api.ControlifyApi;
import dev.isxander.controlify.api.controller.Controller;
import dev.isxander.controlify.api.screenop.ScreenBehaviour;
import net.minecraft.client.gui.screens.Screen;

final class TalkboxScreenBehaviour<T extends Screen & ControllerScreen> implements ScreenBehaviour {
    private final T screen;

    TalkboxScreenBehaviour(T screen) {
        this.screen = screen;
    }

    @Override
    public void handleNavigation(Controller controller, Runnable original) {
        ControlContext context = screen.controlContext();
        if (context.usesDefaultNavigation()) {
            original.run();
        }
    }

    @Override
    public void handleInteraction(Controller controller, Runnable original) {
        original.run();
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
                boolean pressed = TalkboxControlify.held(action, controller);
                if (TalkboxControlify.pressed(action, controller)) {
                    pressed = true;
                }
                screen.onControl(action, pressed);
                if (TalkboxClient.currentScreen() != screen) {
                    return;
                }
            }
        }
    }
}
