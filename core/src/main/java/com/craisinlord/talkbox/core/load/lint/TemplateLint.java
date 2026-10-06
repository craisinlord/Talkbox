package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.template.ParamType;
import com.craisinlord.talkbox.core.load.template.TemplateInstance;
import com.google.gson.JsonElement;
import java.util.Map;
import java.util.Optional;

final class TemplateLint {
    private TemplateLint() {}

    static void check(ContentSet content, LintReport report) {
        for (TemplateInstance instance : content.templates().instances().values()) {
            for (Map.Entry<String, JsonElement> entry : instance.values().entrySet()) {
                if (instance.types().get(entry.getKey()) == ParamType.DIALOGUE) {
                    check(content, instance, entry.getKey(), entry.getValue().getAsString(), report.sink(ContentKey.dialogue(instance.dialogue())));
                }
            }
        }
    }

    private static void check(ContentSet content, TemplateInstance instance, String param, String value, LintSink sink) {
        String what = "Parameter '" + param + "' of template " + instance.template();
        Optional<DialogueDefinition> dialogue = ParamType.dialogueId(value, instance.owner().id().namespace()).flatMap(content::dialogue);
        if (dialogue.isEmpty()) {
            sink.error("", what + " names an unknown dialogue " + value);
            return;
        }
        ParamType.dialogueNode(value).filter(node -> dialogue.get().node(node).isEmpty())
                .ifPresent(node -> sink.error("", what + " names an unknown node '" + node + "' in dialogue " + dialogue.get().id()));
    }
}
