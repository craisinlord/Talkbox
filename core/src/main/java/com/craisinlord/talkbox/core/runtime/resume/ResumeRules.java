package com.craisinlord.talkbox.core.runtime.resume;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.ContentLookup;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import java.util.Optional;

public final class ResumeRules {
    private ResumeRules() {}

    public static boolean resumesOn(TriggerKind trigger) {
        return trigger != TriggerKind.COMMAND && trigger != TriggerKind.API;
    }

    public static boolean interrupts(EndReason reason) {
        return reason == EndReason.CLOSED_BY_PLAYER || reason == EndReason.REPLACED || reason == EndReason.STOPPED;
    }

    public static Optional<String> problem(ResumePoint point, ContentLookup content, long now) {
        Optional<DialogueDefinition> owner = content.dialogue(point.owner());
        if (owner.isEmpty()) {
            return Optional.of("dialogue " + point.owner() + " no longer exists");
        }
        if (!owner.get().resumable()) {
            return Optional.of("dialogue " + point.owner() + " is no longer resumable");
        }
        if (owner.get().resume().expired(point.savedAt(), now)) {
            return Optional.of("it expired " + (now - point.savedAt() - owner.get().resume().expiresTicks()) + " tick(s) ago");
        }
        return broken(point, content);
    }

    public static Optional<String> broken(ResumePoint point, ContentLookup content) {
        Optional<String> missing = missing(content, point.position().dialogue(), point.position().node());
        if (missing.isPresent()) {
            return missing;
        }
        for (ResumePoint.Call call : point.calls()) {
            Optional<String> broken = missing(content, call);
            if (broken.isPresent()) {
                return broken;
            }
        }
        return Optional.empty();
    }

    private static Optional<String> missing(ContentLookup content, ResumePoint.Call call) {
        if (call.then() instanceof Target.Node node) {
            return missing(content, call.dialogue(), node.node());
        }
        if (call.then() instanceof Target.Dialogue dialogue) {
            return missing(content, dialogue.dialogue(), dialogue.node());
        }
        return missing(content, call.dialogue(), null);
    }

    private static Optional<String> missing(ContentLookup content, TbId dialogue, String node) {
        Optional<DialogueDefinition> found = content.dialogue(dialogue);
        if (found.isEmpty()) {
            return Optional.of("dialogue " + dialogue + " no longer exists");
        }
        return node == null || found.get().node(node).isPresent() ? Optional.empty()
                : Optional.of("node '" + node + "' of " + dialogue + " no longer exists");
    }
}
