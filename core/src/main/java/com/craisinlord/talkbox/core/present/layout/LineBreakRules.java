package com.craisinlord.talkbox.core.present.layout;

final class LineBreakRules {
    private static final String NOT_AT_LINE_START = ",.!?:;)]}%¢°»’”‐–‥…‰′″›‼"
            + "⁇⁈⁉℃、。々〉》」』】〕〗〙〛〜〞〟〻"
            + "ぁぃぅぇぉっゃゅょゎゕゖ゛゜ゝゞ゠"
            + "ァィゥェォッャュョヮヵヶ・ーヽヾ"
            + "！％），．：；？］｝～｠｡｣､･ｰﾞﾟ";
    private static final String NOT_AT_LINE_END = "([{$£¥«‘“‹₩〈《「『【〔〖〘〚"
            + "〝＄（［｛｟｢￥￦";
    private static final String TOGETHER = "—―‥…";

    private LineBreakRules() {}

    static boolean breaksBetween(int before, int after) {
        if (!breakable(before) && !breakable(after)) {
            return false;
        }
        if (continues(after) || joins(before)) {
            return false;
        }
        if (before == after && TOGETHER.indexOf(after) >= 0) {
            return false;
        }
        return NOT_AT_LINE_START.indexOf(after) < 0 && NOT_AT_LINE_END.indexOf(before) < 0 && !smallKana(after);
    }

    static boolean breakable(int codePoint) {
        if (codePoint < 0x2E80) {
            return false;
        }
        if (Character.isIdeographic(codePoint) || codePoint >= 0x3000 && codePoint <= 0x303F || codePoint >= 0xFF01 && codePoint <= 0xFF65
                || codePoint >= 0xFFE0 && codePoint <= 0xFFE6) {
            return true;
        }
        Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
        return script == Character.UnicodeScript.HIRAGANA || script == Character.UnicodeScript.KATAKANA
                || script == Character.UnicodeScript.BOPOMOFO || codePoint == 0x30FB || codePoint == 0x30FC;
    }

    private static boolean smallKana(int codePoint) {
        return codePoint >= 0x31F0 && codePoint <= 0x31FF || codePoint >= 0xFF67 && codePoint <= 0xFF6F;
    }

    private static boolean joins(int codePoint) {
        return codePoint == 0x200D || codePoint == 0x2060 || codePoint == 0x00A0 || codePoint == 0xFEFF;
    }

    private static boolean continues(int codePoint) {
        if (joins(codePoint) || codePoint >= 0xFE00 && codePoint <= 0xFE0F || codePoint >= 0xE0100 && codePoint <= 0xE01EF) {
            return true;
        }
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK || type == Character.COMBINING_SPACING_MARK;
    }
}
