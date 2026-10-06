package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.relationship.load.RelationshipLint;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ContentLinter {
    private final List<TextValidator> textValidators;
    private final LintLimits limits;

    private ContentLinter(Builder builder) {
        this.textValidators = List.copyOf(builder.textValidators);
        this.limits = builder.limits;
    }

    public static ContentLinter standard() {
        return builder().build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public LintLimits limits() {
        return limits;
    }

    public List<TextValidator> textValidators() {
        return textValidators;
    }

    public LintReport lint(ContentSet content) {
        LintReport report = new LintReport();
        lintInto(content, report);
        return report;
    }

    public void lintInto(ContentSet content, LintReport report) {
        TargetCheck targets = new TargetCheck(content);
        DialogueLint dialogues = new DialogueLint(limits, targets, new TextCheck(textValidators), content);
        NpcLint npcs = new NpcLint(content, targets);
        for (DialogueDefinition dialogue : content.dialogues()) {
            dialogues.check(dialogue, report.sink(ContentKey.dialogue(dialogue.id())));
        }
        for (NpcDefinition npc : content.npcs()) {
            npcs.check(npc, report.sink(ContentKey.npc(npc.id())));
        }
        TemplateLint.check(content, report);
        RelationshipLint.checkContent(content, report);
    }

    public static final class Builder {
        private final List<TextValidator> textValidators = new ArrayList<>();
        private LintLimits limits = LintLimits.DEFAULT;

        private Builder() {}

        public Builder textValidator(TextValidator validator) {
            textValidators.add(Objects.requireNonNull(validator, "validator"));
            return this;
        }

        public Builder limits(LintLimits limits) {
            this.limits = Objects.requireNonNull(limits, "limits");
            return this;
        }

        public ContentLinter build() {
            return new ContentLinter(this);
        }
    }
}
