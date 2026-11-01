package com.craisinlord.talkbox.compat.controlify;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.input.ControllerScreen;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import dev.isxander.controlify.controller.ControllerEntity;
import dev.isxander.controlify.screenop.ScreenProcessor;
import dev.isxander.controlify.virtualmouse.VirtualMouseBehaviour;
import net.minecraft.client.gui.screens.Screen;

final class TalkboxScreenProcessor<T extends Screen & ControllerScreen> extends ScreenProcessor<T> {
    TalkboxScreenProcessor(T screen) {
        super(screen);
    }

    @Override
    public void onControllerUpdate(ControllerEntity controller) {
        ControlContext context = screen.controlContext();
        if (context.usesDefaultNavigation()) {
            super.onControllerUpdate(controller);
        }
        for (ControllerAction action : ControllerAction.values()) {
            if (!action.screenOnly()) {
                continue;
            }
            if (TalkboxControlify.justPressed(action, controller)) {
                screen.onControl(action, true);
            } else if (TalkboxControlify.justReleased(action, controller)) {
                screen.onControl(action, false);
            }
            if (TalkboxClient.currentScreen() != screen) {
                return;
            }
        }
    }

    @Override
    public VirtualMouseBehaviour virtualMouseBehaviour() {
        return VirtualMouseBehaviour.DISABLED;
    }
}
