package com.craisinlord.talkbox.core.bark.load;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkLine;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.lint.MisplacedCues;
import com.craisinlord.talkbox.core.load.lint.TextIssue;
import com.craisinlord.talkbox.core.load.lint.TextValidator;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;

public final class BarkLint {
    private static final Set<String> OUTCOMES = outcomes();
    private static final Function<ContentSet, Set<TbId>> USED = BarkLint::usedBarkSets;

    private final TextValidator textValidator;

    public BarkLint(TextValidator textValidator) {
        this.textValidator = textValidator == null ? TextValidator.NONE : textValidator;
    }

    public void check(BarkSet set, ContentSet content, ParseContext ctx) {
        if (set.barks().isEmpty()) {
            ctx.at("barks").warn("This bark set has no barks");
        }
        for (int i = 0; i < set.barks().size(); i++) {
            Bark bark = set.barks().get(i);
            ParseContext at = ctx.at("barks").at(i);
            checkBark(set, bark, at, content);
            checkShadowed(set, bark, at);
        }
        checkUsage(set, content, ctx);
    }

    public static List<ContentProblems.Problem> missingBarkSets(ContentSet content) {
        Set<TbId> known = BarkCategoryLoader.all(content).keySet();
        List<ContentProblems.Problem> problems = new ArrayList<>();
        for (NpcDefinition npc : content.npcs()) {
            if (npc.barks() != null && !known.contains(npc.barks())) {
                problems.add(new ContentProblems.Problem(ContentProblems.Severity.WARNING, npc.id(), "barks",
                        "Unknown bark set '" + npc.barks() + "'"));
            }
        }
        return problems;
    }

    private void checkBark(BarkSet set, Bark bark, ParseContext ctx, ContentSet content) {
        if (bark.triggers().isEmpty()) {
            ctx.at("trigger").warn("Bark '" + bark.key() + "' has no trigger and never plays");
        }
        if (bark.once() && bark.cooldownTicks() > 0) {
            ctx.at("cooldown").warn("\"cooldown\" has no effect on a bark that plays \"once\"");
        }
        if (bark.once() && bark.maxPerDay() > 0) {
            ctx.at("max_per_day").warn("\"max_per_day\" has no effect on a bark that plays \"once\"");
        }
        if (bark.weight() == 0) {
            ctx.at("weight").info("Weight 0: this bark only plays when nothing else ties with it");
        }
        if (set.speakerFor(bark) == null) {
            ctx.at("speaker").info("No speaker set; the client uses the narrator style");
        }
        for (int t = 0; t < bark.triggers().size(); t++) {
            BarkTriggerSpec spec = bark.triggers().get(t);
            ParseContext at = bark.triggers().size() == 1 ? ctx.at("trigger") : ctx.at("trigger").at(t);
            if (spec instanceof BarkTriggerSpec.Quest quest && quest.quest() != null
                    && !content.contains(ContentCategories.QUEST, quest.quest())) {
                at.at("quest").warn("Unknown quest '" + quest.quest() + "'");
            }
            if (spec instanceof BarkTriggerSpec.DialogueEnd end) {
                if (end.dialogue() != null && content.dialogue(end.dialogue()).isEmpty()) {
                    at.at("dialogue").warn("Unknown dialogue '" + end.dialogue() + "'");
                }
                for (String outcome : end.outcomes()) {
                    if (!OUTCOMES.contains(outcome)) {
                        at.at("outcome").warn("Unknown outcome '" + outcome + "'; expected one of " + OUTCOMES);
                    }
                }
            }
            if (spec instanceof BarkTriggerSpec.Idle && bark.cooldownTicks() == 0 && !bark.once() && bark.maxPerDay() == 0) {
                at.info("Idle bark without cooldown: it can repeat every idle interval");
            }
        }
        for (int l = 0; l < bark.lines().size(); l++) {
            BarkLine line = bark.lines().get(l);
            ParseContext at = ctx.at("lines").at(l);
            validateText(line.text(), at);
            if (line.text() instanceof TextSource.Literal literal && literal.text().isBlank()) {
                at.warn("Empty bark line");
            }
        }
    }

    private void validateText(TextSource source, ParseContext ctx) {
        String text = null;
        if (source instanceof TextSource.Literal literal) {
            text = literal.text();
        } else if (source instanceof TextSource.Translated translated) {
            text = translated.fallback();
        }
        if (text == null) {
            return;
        }
        if (MisplacedCues.in(text)) {
            ctx.warn(MisplacedCues.MESSAGE);
        }
        for (TextIssue issue : textValidator.validate(text)) {
            if (issue.severity() == ContentProblems.Severity.ERROR) {
                ctx.error(issue.describe());
            } else if (issue.severity() == ContentProblems.Severity.WARNING) {
                ctx.warn(issue.describe());
            } else {
                ctx.info(issue.describe());
            }
        }
    }

    private static void checkShadowed(BarkSet set, Bark bark, ParseContext ctx) {
        if (bark.triggers().isEmpty()) {
            return;
        }
        String shadow = null;
        for (BarkTriggerSpec spec : bark.triggers()) {
            String by = shadowOf(set, bark, spec);
            if (by == null) {
                return;
            }
            shadow = by;
        }
        ctx.warn("Bark '" + bark.key() + "' is unreachable: '" + shadow
                + "' has a higher priority, no condition and no cooldown, once or max_per_day limit");
    }

    private static String shadowOf(BarkSet set, Bark bark, BarkTriggerSpec spec) {
        for (Bark other : set.barks()) {
            if (other == bark || other.priority() <= bark.priority() || !alwaysAvailable(other)) {
                continue;
            }
            for (BarkTriggerSpec candidate : other.triggers()) {
                if (candidate.covers(spec)) {
                    return other.key();
                }
            }
        }
        return null;
    }

    private static boolean alwaysAvailable(Bark bark) {
        if (bark.condition() != Condition.ALWAYS || bark.cooldownTicks() > 0 || bark.once() || bark.maxPerDay() > 0) {
            return false;
        }
        for (BarkLine line : bark.lines()) {
            if (line.condition() == Condition.ALWAYS && line.weight() > 0) {
                return true;
            }
        }
        return false;
    }

    private static void checkUsage(BarkSet set, ContentSet content, ParseContext ctx) {
        if (!content.derived(USED).contains(set.id())) {
            ctx.info("No NPC uses this bark set (set \"barks\": \"" + set.id() + "\" in an NPC file)");
        }
    }

    private static Set<TbId> usedBarkSets(ContentSet content) {
        Set<TbId> used = new HashSet<>();
        for (NpcDefinition npc : content.npcs()) {
            if (npc.barks() != null) {
                used.add(npc.barks());
            }
        }
        return used;
    }

    private static Set<String> outcomes() {
        Set<String> names = new TreeSet<>();
        for (EndReason reason : EndReason.values()) {
            names.add(reason.name().toLowerCase(Locale.ROOT));
        }
        return names;
    }
}
