package com.craisinlord.talkbox.core.present.layout;

import java.util.Arrays;

final class LineBreaker {
    static final int DROPPED = -1;

    final int[] lineOf;
    final float[] xOf;
    private float[] lineWidths = new float[4];
    private int lineCount;

    private final LayoutCells cells;
    private final float limit;
    private int line;
    private float cursor;
    private float contentWidth;
    private boolean lineHasContent;
    private boolean lineWasWrapped;
    private int trailingSpaceStart = DROPPED;

    private LineBreaker(LayoutCells cells, float maxWidth) {
        this.cells = cells;
        this.limit = maxWidth > 0 ? maxWidth : Float.POSITIVE_INFINITY;
        this.lineOf = new int[cells.count];
        this.xOf = new float[cells.count];
    }

    static LineBreaker wrap(LayoutCells cells, float maxWidth) {
        LineBreaker breaker = new LineBreaker(cells, maxWidth);
        breaker.run();
        return breaker;
    }

    int lineCount() {
        return lineCount;
    }

    float lineWidth(int index) {
        return lineWidths[index];
    }

    private void run() {
        int i = 0;
        while (i < cells.count) {
            byte kind = cells.kinds[i];
            if (kind == LayoutCells.NEWLINE) {
                lineOf[i] = DROPPED;
                finishLine(false);
                i++;
            } else if (kind == LayoutCells.SPACE) {
                placeSpace(i);
                i++;
            } else {
                int end = kind == LayoutCells.ICON ? i + 1 : wordEnd(i);
                placeWord(i, end);
                i = end;
            }
        }
        recordLineWidth();
        lineCount = line + 1;
    }

    private void placeSpace(int index) {
        if (lineWasWrapped && !lineHasContent) {
            lineOf[index] = DROPPED;
            return;
        }
        if (trailingSpaceStart == DROPPED) {
            trailingSpaceStart = index;
        }
        lineOf[index] = line;
        xOf[index] = cursor;
        cursor += cells.advances[index];
    }

    private void placeWord(int start, int end) {
        float wordWidth = 0f;
        for (int k = start; k < end; k++) {
            wordWidth += cells.advances[k];
        }
        if (lineHasContent && cursor + wordWidth > limit) {
            wrapBefore(start);
        }
        for (int k = start; k < end; k++) {
            if (lineHasContent && cursor + cells.advances[k] > limit) {
                wrapBefore(k);
            }
            lineOf[k] = line;
            xOf[k] = cursor;
            cursor += cells.advances[k];
            contentWidth = cursor;
            lineHasContent = true;
            trailingSpaceStart = DROPPED;
        }
    }

    private void wrapBefore(int index) {
        if (trailingSpaceStart != DROPPED) {
            for (int s = trailingSpaceStart; s < index; s++) {
                if (cells.kinds[s] == LayoutCells.SPACE) {
                    lineOf[s] = DROPPED;
                }
            }
        }
        finishLine(true);
    }

    private void finishLine(boolean wrapped) {
        recordLineWidth();
        line++;
        cursor = 0f;
        contentWidth = 0f;
        lineHasContent = false;
        lineWasWrapped = wrapped;
        trailingSpaceStart = DROPPED;
    }

    private void recordLineWidth() {
        if (line >= lineWidths.length) {
            lineWidths = Arrays.copyOf(lineWidths, Math.max(line + 1, lineWidths.length * 2));
        }
        lineWidths[line] = contentWidth;
    }

    private int wordEnd(int start) {
        int end = start + 1;
        while (end < cells.count && cells.isWordPart(end) && !cells.breaks[end]) {
            end++;
        }
        return end;
    }
}
