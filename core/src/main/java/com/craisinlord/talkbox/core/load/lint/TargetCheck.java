package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import java.util.Optional;

public final class TargetCheck {
    private final ContentSet content;

    public TargetCheck(ContentSet content) {
        this.content = content;
    }

    public void check(DialogueDefinition owner, Target target, String location, LintSink sink) {
        if (target instanceof Target.Node node) {
            if (owner.node(node.node()).isEmpty()) {
                sink.error(location, "Unknown node '" + node.node() + "'" + suggest(node.node(), owner));
            }
        } else if (target instanceof Target.Dialogue dialogue) {
            checkDialogue(dialogue.dialogue(), dialogue.node(), location, sink);
        } else if (target instanceof Target.Trade trade) {
            checkCategory(ContentCategories.TRADE, trade.trade(), location, sink);
        } else if (target instanceof Target.Sequence sequence) {
            checkCategory(ContentCategories.SEQUENCE, sequence.sequence(), location, sink);
        }
    }

    public void checkDialogue(TbId id, String node, String location, LintSink sink) {
        Optional<DialogueDefinition> target = content.dialogue(id);
        if (target.isEmpty()) {
            sink.error(location, "Unknown dialogue '" + id + "'");
            return;
        }
        if (node != null) {
            if (target.get().node(node).isEmpty()) {
                sink.error(location, "Dialogue '" + id + "' has no node '" + node + "'" + suggest(node, target.get()));
            }
        } else if (target.get().entries().isEmpty()) {
            sink.error(location, "Dialogue '" + id + "' has no entries to start from; name a node with '#node'");
        }
    }

    private void checkCategory(String category, TbId id, String location, LintSink sink) {
        if (content.categories().contains(category) && !content.contains(category, id)) {
            sink.error(location, "Unknown " + category + " '" + id + "'");
        }
    }

    private static String suggest(String node, DialogueDefinition dialogue) {
        return Suggestions.didYouMean(node, dialogue.nodes().keySet());
    }
}
