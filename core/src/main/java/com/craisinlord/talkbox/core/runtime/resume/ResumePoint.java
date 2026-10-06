package com.craisinlord.talkbox.core.runtime.resume;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.api.Value;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record ResumePoint(TbId npc, TbId start, TbId owner, ResumePosition position, List<Call> calls, Map<String, Value> variables, long savedAt,
        String reason) {
    public record Call(TbId dialogue, Target then) {
        public Call {
            Objects.requireNonNull(dialogue, "dialogue");
        }
    }

    public ResumePoint {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(position, "position");
        calls = calls == null ? List.of() : List.copyOf(calls);
        variables = variables == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(variables));
        reason = reason == null ? "" : reason;
    }

    public static String key(TbId npc, TbId start) {
        return npc != null ? "npc " + npc : "dialogue " + start;
    }

    public String key() {
        return key(npc, start);
    }

    public boolean involves(TbId dialogue) {
        return start.equals(dialogue) || owner.equals(dialogue) || position.dialogue().equals(dialogue);
    }

    public boolean matches(TbId npcOrNull, TbId dialogueOrNull) {
        return (npcOrNull == null || npcOrNull.equals(npc)) && (dialogueOrNull == null || involves(dialogueOrNull));
    }
}
