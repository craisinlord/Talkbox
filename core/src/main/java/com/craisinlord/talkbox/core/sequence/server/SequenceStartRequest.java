package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.markup.ValueResolver;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

public record SequenceStartRequest(
        UUID player,
        TbId sequence,
        UUID sessionId,
        Map<String, NpcHandle> cast,
        ActionContext actions,
        ValueResolver values,
        Consumer<SequenceOutcome> onEnd) {

    public SequenceStartRequest {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(sequence, "sequence");
        cast = cast == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(cast));
        values = values == null ? event -> null : values;
        onEnd = onEnd == null ? outcome -> {} : onEnd;
    }

    public static SequenceStartRequest standalone(UUID player, TbId sequence, Map<String, NpcHandle> cast, ActionContext actions) {
        return new SequenceStartRequest(player, sequence, null, cast, actions, null, null);
    }

    public SequenceStartRequest inSession(UUID session, Consumer<SequenceOutcome> callback) {
        return new SequenceStartRequest(player, sequence, session, cast, actions, values, callback);
    }

    public SequenceStartRequest withValues(ValueResolver resolver) {
        return new SequenceStartRequest(player, sequence, sessionId, cast, actions, resolver, onEnd);
    }

    public SequenceStartRequest withCallback(Consumer<SequenceOutcome> callback) {
        return new SequenceStartRequest(player, sequence, sessionId, cast, actions, values, callback);
    }
}
