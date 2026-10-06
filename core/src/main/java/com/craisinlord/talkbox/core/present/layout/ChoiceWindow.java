package com.craisinlord.talkbox.core.present.layout;

public final class ChoiceWindow {
    private static final int NONE = -1;

    private int contentHeight;
    private int visibleHeight;
    private double position;
    private int followed = NONE;

    public void resize(int content, int available) {
        int visible = Math.min(content, Math.max(0, available));
        if (content != contentHeight || visible != visibleHeight) {
            contentHeight = content;
            visibleHeight = visible;
            followed = NONE;
        }
        position = clamp(position);
    }

    public void reset() {
        position = 0.0;
        followed = NONE;
    }

    public void follow(int row, int top, int height) {
        if (row == followed) {
            return;
        }
        followed = row;
        if (row < 0) {
            return;
        }
        if (top < offset() || height >= visibleHeight) {
            position = clamp(top);
        } else if (top + height > offset() + visibleHeight) {
            position = clamp(top + height - visibleHeight);
        }
    }

    public void hold(int row) {
        followed = row;
    }

    public boolean scroll(double pixels) {
        if (!scrolls()) {
            return false;
        }
        position = clamp(position + pixels);
        return true;
    }

    public int visibleHeight() {
        return visibleHeight;
    }

    public int offset() {
        return (int) Math.round(position);
    }

    public boolean scrolls() {
        return contentHeight > visibleHeight;
    }

    public boolean moreAbove() {
        return offset() > 0;
    }

    public boolean moreBelow() {
        return offset() < contentHeight - visibleHeight;
    }

    public boolean shows(int top, int height) {
        return top + height > offset() && top < offset() + visibleHeight;
    }

    private double clamp(double value) {
        return Double.isNaN(value) ? 0.0 : Math.max(0.0, Math.min(contentHeight - visibleHeight, value));
    }
}
