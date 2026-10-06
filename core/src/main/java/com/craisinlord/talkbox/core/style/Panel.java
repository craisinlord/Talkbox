package com.craisinlord.talkbox.core.style;

import java.util.List;

public interface Panel {
    Insets slices();

    List<PanelLayer> layers();

    default int frame() {
        return 0;
    }

    default int opening() {
        return 0;
    }

    default int bottomFrame() {
        return 0;
    }

    default int layersBehind() {
        List<PanelLayer> layers = layers();
        for (int i = 0; i < layers.size(); i++) {
            if (layers.get(i).inFront()) {
                return i;
            }
        }
        return layers.size();
    }
}
