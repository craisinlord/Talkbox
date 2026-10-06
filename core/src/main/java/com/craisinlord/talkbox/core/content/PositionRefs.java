package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.parse.Keys;
import java.util.List;
import java.util.OptionalInt;

public final class PositionRefs {
    private PositionRefs() {}

    public static String choice(ContentLookup content, String written) {
        int hash = written.indexOf('#');
        int colon = written.lastIndexOf(':');
        if (hash < 0 || colon < hash || !Keys.isIndexKey(written.substring(colon + 1))) {
            return written;
        }
        TbId id = TbId.tryParse(written.substring(0, hash), TbId.DEFAULT_NAMESPACE);
        DialogueDefinition dialogue = id == null ? null : content.dialogue(id).orElse(null);
        String node = written.substring(hash + 1, colon);
        if (dialogue == null || !(dialogue.node(node).orElse(null) instanceof Node.Choices choices)) {
            return written;
        }
        return dialogue.contentRef(node, choiceKey(choices.choices(), written.substring(colon + 1)));
    }

    private static String choiceKey(List<Choice> choices, String written) {
        for (Choice choice : choices) {
            if (choice.key().equals(written)) {
                return written;
            }
        }
        OptionalInt position = Keys.position(written, choices.size());
        return position.isPresent() ? choices.get(position.getAsInt()).key() : written;
    }
}
