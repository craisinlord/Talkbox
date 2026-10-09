package com.craisinlord.talkbox.client;

public final class HudVisibility {
    private boolean hidden;
    private boolean cinematicHidden;

    public boolean hidden() {
        return hidden || cinematicHidden;
    }

    public void setHidden(boolean hidden) {
        this.hidden = hidden;
    }

    public void setCinematicHidden(boolean hidden) {
        this.cinematicHidden = hidden;
    }
}
