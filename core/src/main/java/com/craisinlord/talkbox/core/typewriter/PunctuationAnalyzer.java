package com.craisinlord.talkbox.core.typewriter;

final class PunctuationAnalyzer {
    private PunctuationAnalyzer() {
    }

    static PunctuationClass[] pausesBefore(String text, PunctuationPauses pauses) {
        int length = text.length();
        PunctuationClass[] before = new PunctuationClass[length];
        int lastVisible = length - 1;
        while (lastVisible >= 0 && Character.isWhitespace(text.charAt(lastVisible))) {
            lastVisible--;
        }
        int i = 0;
        while (i < length) {
            PunctuationClass first = PunctuationClass.of(text.charAt(i));
            if (first == PunctuationClass.NONE) {
                i++;
                continue;
            }
            int runStart = i;
            PunctuationClass strongest = PunctuationClass.NONE;
            int periods = 0;
            int marks = 0;
            char lastMark = 0;
            while (i < length) {
                char c = text.charAt(i);
                PunctuationClass type = PunctuationClass.of(c);
                if (type != PunctuationClass.NONE) {
                    strongest = strongest.max(type);
                    marks++;
                    lastMark = c;
                    if (c == '.') {
                        periods++;
                    }
                } else if (!isClosingMark(c)) {
                    break;
                }
                i++;
            }
            int runEnd = i;
            if (runEnd > lastVisible) {
                continue;
            }
            if (!PunctuationClass.isFullWidth(lastMark) && Character.isLetterOrDigit(text.charAt(runEnd))) {
                continue;
            }
            if (periods >= 2) {
                strongest = PunctuationClass.LONGER;
            } else if (marks == 1 && lastMark == '.' && isAbbreviation(text, runStart, pauses)) {
                continue;
            }
            before[runEnd] = strongest;
        }
        return before;
    }

    private static boolean isAbbreviation(String text, int periodIndex, PunctuationPauses pauses) {
        int wordStart = periodIndex;
        while (wordStart > 0) {
            char previous = text.charAt(wordStart - 1);
            if (Character.isLetter(previous) || (previous == '.' && wordStart - 1 > 0 && Character.isLetter(text.charAt(wordStart - 2)))) {
                wordStart--;
            } else {
                break;
            }
        }
        if (wordStart == periodIndex) {
            return false;
        }
        String word = text.substring(wordStart, periodIndex);
        if (word.length() == 1 && Character.isUpperCase(word.charAt(0))) {
            return true;
        }
        return pauses.isAbbreviation(word);
    }

    private static boolean isClosingMark(char c) {
        switch (c) {
            case '"':
            case '\'':
            case ')':
            case ']':
            case '}':
            case '»':
            case '”':
            case '’':
            case '」':
            case '』':
            case '）':
                return true;
            default:
                return false;
        }
    }
}
