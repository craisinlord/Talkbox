package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition.PortraitPlacement;

public final class ConversationLayout {
    public static final int MARGIN = 8;
    public static final int GAP = 4;
    public static final int PORTRAIT_SIZE = 56;
    public static final int MIN_TEXT_LINES = 3;
    public static final int NAME_PLATE_INSET = 6;
    public static final int NAME_PLATE_OVERLAP = 3;
    public static final int MIN_TEXT_WIDTH = 64;

    private int boxX;
    private int boxY;
    private int boxWidth;
    private int boxHeight;
    private int textX;
    private int textY;
    private int textWidth;
    private int contentRight;
    private int portraitX;
    private int portraitY;
    private boolean portraitVisible;

    public void compute(int screenWidth, int screenHeight, ThemeDefinition theme, boolean wantsPortrait,
            int lineHeight, TextHeightProvider textHeight) {
        portraitVisible = wantsPortrait && theme.portraitPlacement() != PortraitPlacement.NONE;
        int portraitSpace = portraitVisible ? PORTRAIT_SIZE + GAP : 0;
        int available = Math.max(MIN_TEXT_WIDTH + theme.padding().horizontal(), screenWidth - MARGIN * 2 - portraitSpace);
        boxWidth = theme.dialogueWidth(available);
        Insets padding = theme.dialoguePadding(boxWidth);
        textWidth = Math.max(MIN_TEXT_WIDTH, boxWidth - padding.horizontal());
        int content = Math.max(textHeight.height(textWidth), lineHeight * MIN_TEXT_LINES);
        boxHeight = content + padding.vertical();
        if (portraitVisible) {
            boxHeight = Math.max(boxHeight, PORTRAIT_SIZE);
        }
        int groupWidth = boxWidth + portraitSpace;
        int groupX = (screenWidth - groupWidth) / 2;
        boxY = screenHeight - MARGIN - boxHeight;
        boolean right = theme.portraitPlacement() == PortraitPlacement.RIGHT;
        boxX = portraitVisible && !right ? groupX + portraitSpace : groupX;
        portraitX = right ? boxX + boxWidth + GAP : groupX;
        portraitY = boxY + boxHeight - PORTRAIT_SIZE;
        textX = boxX + padding.left();
        textY = boxY + padding.top();
        contentRight = boxRight() - (padding.right() - theme.padding().right());
    }

    public int boxX() {
        return boxX;
    }

    public int boxY() {
        return boxY;
    }

    public int boxWidth() {
        return boxWidth;
    }

    public int boxHeight() {
        return boxHeight;
    }

    public int boxRight() {
        return boxX + boxWidth;
    }

    public int contentRight() {
        return contentRight;
    }

    public int boxBottom() {
        return boxY + boxHeight;
    }

    public int textX() {
        return textX;
    }

    public int textY() {
        return textY;
    }

    public int textWidth() {
        return textWidth;
    }

    public boolean portraitVisible() {
        return portraitVisible;
    }

    public int portraitX() {
        return portraitX;
    }

    public int portraitY() {
        return portraitY;
    }

    public int namePlateX() {
        return boxX + NAME_PLATE_INSET;
    }

    public int namePlateY(int plateHeight) {
        return boxY - plateHeight + NAME_PLATE_OVERLAP;
    }

    public float centerX() {
        return boxX + boxWidth / 2f;
    }

    public float centerY() {
        return boxY + boxHeight / 2f;
    }

    public boolean insideBox(double x, double y) {
        return x >= boxX && x < boxRight() && y >= boxY && y < boxBottom();
    }

    @FunctionalInterface
    public interface TextHeightProvider {
        int height(int maxWidth);
    }
}
