package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.text.StyledText;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class ParseRun {
    private final String source;
    private final MarkupMode mode;
    private final TagLookup tags;
    private final SubstitutionResolver substitutions;
    private final StringBuilder text;
    private final List<StyledText.Span> spanSlots = new ArrayList<>();
    private final List<StyledText.Event> events = new ArrayList<>();
    private final List<MarkupDiagnostic> diagnostics = new ArrayList<>();
    private final List<OpenTag> openTags = new ArrayList<>();
    private final Map<String, Integer> rejectedOpeners = new HashMap<>();

    private record OpenTag(String name, String value, Map<String, String> attributes, int start, int slot, int column) {
    }

    ParseRun(String source, MarkupMode mode, TagLookup tags, SubstitutionResolver substitutions) {
        this.source = source;
        this.mode = mode;
        this.tags = tags;
        this.substitutions = substitutions;
        this.text = new StringBuilder(source.length());
    }

    MarkupResult run() {
        int length = source.length();
        int i = 0;
        while (i < length) {
            char c = source.charAt(i);
            if (c == '\\' && i + 1 < length && isEscapable(source.charAt(i + 1))) {
                text.append(source.charAt(i + 1));
                i += 2;
            } else if (c == '[') {
                i = handleOpenBracket(i);
            } else {
                if (c == ']') {
                    problem(i + 1, "Unescaped ']'; write \\] for a literal bracket");
                }
                text.append(c);
                i++;
            }
        }
        autoCloseRemaining();
        List<StyledText.Span> spans = new ArrayList<>(spanSlots.size());
        for (StyledText.Span span : spanSlots) {
            if (span != null) {
                spans.add(span);
            }
        }
        return new MarkupResult(new StyledText(text.toString(), spans, events), diagnostics);
    }

    private int handleOpenBracket(int index) {
        int close = TagLexer.findTagEnd(source, index);
        if (close == TagLexer.NOT_A_TAG) {
            problem(index + 1, "Unterminated tag; write \\[ for a literal bracket");
            text.append('[');
            return index + 1;
        }
        handleTag(TagLexer.lex(source, index, close));
        return close + 1;
    }

    private void handleTag(RawTag tag) {
        switch (tag.form()) {
            case BROKEN:
                reject(tag, tag.problem());
                break;
            case CLOSE_ALL:
                if (openTags.isEmpty()) {
                    warning(tag.column(), "[/] has no open tags to close");
                } else {
                    closeDownTo(0);
                }
                break;
            case CLOSE:
                handleCloser(tag);
                break;
            default:
                handleOpener(tag);
                break;
        }
    }

    private void handleOpener(RawTag tag) {
        Optional<TagSpec> found = tags.find(tag.name());
        if (found.isEmpty()) {
            reject(tag, "Unknown tag [" + tag.name() + "]");
            return;
        }
        TagSpec spec = found.get();
        boolean selfClosing = tag.form() == RawTag.Form.SELF_CLOSING;
        if (selfClosing && !spec.kind().allowsPoint()) {
            reject(tag, "[" + tag.name() + "] is a range tag; close it with [/" + tag.name() + "] instead of '/]'");
            return;
        }
        if (!selfClosing && !spec.kind().allowsRange()) {
            reject(tag, "[" + tag.name() + "] is a point tag and must self-close, e.g. [" + tag.name() + "=.../]");
            return;
        }
        Optional<String> problem = spec.check(tag.value(), tag.attributes());
        if (problem.isPresent()) {
            reject(tag, problem.get());
            return;
        }
        if (selfClosing) {
            StyledText.Event event = new StyledText.Event(tag.name(), tag.value(), tag.attributes(), text.length());
            String replacement = spec.substitution() && substitutions != null ? substitutions.resolve(event) : null;
            if (replacement != null) {
                text.append(replacement);
            } else {
                events.add(event);
            }
        } else {
            openTags.add(new OpenTag(tag.name(), tag.value(), tag.attributes(), text.length(), spanSlots.size(), tag.column()));
            spanSlots.add(null);
        }
    }

    private void handleCloser(RawTag tag) {
        int match = findOpen(tag.name());
        int top = openTags.size() - 1;
        if (match == top && match >= 0) {
            closeDownTo(match);
            return;
        }
        if (match >= 0) {
            String expected = openTags.get(top).name();
            String message = "Mismatched [/" + tag.name() + "]; expected [/" + expected + "] first";
            if (mode == MarkupMode.STRICT) {
                problem(tag.column(), message);
                closeDownTo(match);
            } else {
                warning(tag.column(), message);
                text.append(source, tag.start(), tag.end());
            }
            return;
        }
        Integer rejected = rejectedOpeners.get(tag.name());
        if (rejected != null) {
            if (rejected == 1) {
                rejectedOpeners.remove(tag.name());
            } else {
                rejectedOpeners.put(tag.name(), rejected - 1);
            }
            renderRejected(tag);
            return;
        }
        reject(tag, "[/" + tag.name() + "] has no matching opening tag");
    }

    private int findOpen(String name) {
        for (int i = openTags.size() - 1; i >= 0; i--) {
            if (openTags.get(i).name().equals(name)) {
                return i;
            }
        }
        return -1;
    }

    private void closeDownTo(int stackIndex) {
        int end = text.length();
        for (int i = openTags.size() - 1; i >= stackIndex; i--) {
            OpenTag open = openTags.remove(i);
            spanSlots.set(open.slot(), new StyledText.Span(open.name(), open.value(), open.attributes(), open.start(), end));
        }
    }

    private void autoCloseRemaining() {
        for (int i = openTags.size() - 1; i >= 0; i--) {
            OpenTag open = openTags.get(i);
            warning(open.column(), "[" + open.name() + "] was never closed; closed at end of line");
        }
        closeDownTo(0);
    }

    private void reject(RawTag tag, String message) {
        problem(tag.column(), message);
        if (tag.isOpener()) {
            rejectedOpeners.merge(tag.name(), 1, Integer::sum);
        }
        renderRejected(tag);
    }

    private void renderRejected(RawTag tag) {
        if (mode == MarkupMode.LENIENT) {
            text.append(source, tag.start(), tag.end());
        }
    }

    private void problem(int column, String message) {
        MarkupDiagnostic.Severity severity = mode == MarkupMode.STRICT
                ? MarkupDiagnostic.Severity.ERROR
                : MarkupDiagnostic.Severity.WARNING;
        diagnostics.add(new MarkupDiagnostic(severity, column, message));
    }

    private void warning(int column, String message) {
        diagnostics.add(new MarkupDiagnostic(MarkupDiagnostic.Severity.WARNING, column, message));
    }

    private static boolean isEscapable(char c) {
        return c == '[' || c == ']' || c == '\\';
    }
}
