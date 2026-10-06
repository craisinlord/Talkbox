package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.content.TextSource;
import java.util.List;

final class TextCheck {
    private final List<TextValidator> validators;

    TextCheck(List<TextValidator> validators) {
        this.validators = validators;
    }

    void check(DialogueDefinition dialogue, LintSink sink) {
        if (validators.isEmpty()) {
            return;
        }
        for (Node node : dialogue.nodes().values()) {
            String base = "nodes." + node.id();
            if (node instanceof Node.Lines lines) {
                for (int i = 0; i < lines.lines().size(); i++) {
                    Line line = lines.lines().get(i);
                    validate(line.text(), base + ".lines[" + i + "]", true, sink);
                }
            } else if (node instanceof Node.Choices choices) {
                validate(choices.prompt(), base + ".prompt", sink);
                for (int i = 0; i < choices.choices().size(); i++) {
                    Choice choice = choices.choices().get(i);
                    validate(choice.text(), base + ".choices[" + i + "].text", sink);
                    validate(choice.lockedHint(), base + ".choices[" + i + "].locked_hint", sink);
                }
            } else if (node instanceof Node.HandIn handIn) {
                validate(handIn.prompt(), base + ".prompt", sink);
            } else if (node instanceof Node.Input input) {
                validate(input.prompt(), base + ".prompt", sink);
            }
        }
        if (dialogue.resumable()) {
            ResumeSettings resume = dialogue.resume();
            if (resume.bridge() != null) {
                validate(resume.bridge().text(), "resume.bridge", true, sink);
            }
            validate(resume.prompt(), "resume.prompt", sink);
            validate(resume.continueText(), "resume.continue", sink);
            validate(resume.restartText(), "resume.restart", sink);
        }
    }

    private void validate(TextSource source, String location, LintSink sink) {
        validate(source, location, false, sink);
    }

    private void validate(TextSource source, String location, boolean line, LintSink sink) {
        String text = textOf(source);
        if (text == null) {
            return;
        }
        if (!line && MisplacedCues.in(text)) {
            sink.warning(location, MisplacedCues.MESSAGE);
        }
        for (TextValidator validator : validators) {
            for (TextIssue issue : validator.validate(text)) {
                sink.report(issue.severity(), location, issue.describe());
            }
        }
    }

    private static String textOf(TextSource source) {
        if (source instanceof TextSource.Literal literal) {
            return literal.text();
        }
        if (source instanceof TextSource.Translated translated) {
            return translated.fallback();
        }
        return null;
    }
}
