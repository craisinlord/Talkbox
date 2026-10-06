package com.craisinlord.talkbox.core.present.layout;

public record PanelAnchor(int right, int boxTop, int plateRight, int plateTop, int gap) {
    public static PanelAnchor withoutPlate(int right, int boxTop, int gap) {
        return new PanelAnchor(right, boxTop, Integer.MIN_VALUE / 2, boxTop, gap);
    }

    public int left(int panelWidth) {
        return right - panelWidth;
    }

    public int room(int panelWidth, int wanted) {
        int room = boxTop - gap;
        return wanted <= room || !reachesPlate(panelWidth) ? room : Math.min(room, plateTop - gap);
    }

    private boolean reachesPlate(int panelWidth) {
        return left(panelWidth) < plateRight + gap;
    }

    public int top(int panelWidth, int panelHeight) {
        int bottom = boxTop - gap;
        if (reachesPlate(panelWidth)) {
            bottom = Math.min(bottom, Math.max(plateTop - gap, panelHeight));
        }
        return bottom - panelHeight;
    }
}
