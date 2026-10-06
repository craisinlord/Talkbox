package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;

record Prompt(DialogueDefinition dialogue, Node node, ChoiceMenu menu) {
    Prompt(DialogueDefinition dialogue, Node node) {
        this(dialogue, node, ChoiceMenu.EMPTY);
    }

    String nodeRef() {
        return dialogue.id() + "#" + node.id();
    }
}
