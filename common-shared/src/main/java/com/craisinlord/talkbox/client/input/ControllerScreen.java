package com.craisinlord.talkbox.client.input;

import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;

public interface ControllerScreen {
    ControlContext controlContext();

    void onControl(ControllerAction action, boolean pressed);
}
