package com.craisinlord.talkbox.core.content;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record DialogueDefinition(
        TbId id,
        int format,
        TbId defaultSpeaker,
        List<Entry> entries,
        Map<String, Node> nodes,
        boolean resumable,
        TbId theme,
        ResumeSettings resume,
        List<TbId> cast,
        TbId camera,
        Boolean endOnDamage) {
    public static final int CURRENT_FORMAT = 1;
    public static final int MAX_CAST = 8;

    public DialogueDefinition {
        Objects.requireNonNull(id, "id");
        entries = List.copyOf(entries);
        nodes = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(nodes));
        resume = resume == null ? ResumeSettings.DEFAULT : resume;
        cast = cast == null ? List.of() : List.copyOf(cast);
    }

    public DialogueDefinition(TbId id, int format, TbId defaultSpeaker, List<Entry> entries, Map<String, Node> nodes, boolean resumable, TbId theme,
            ResumeSettings resume) {
        this(id, format, defaultSpeaker, entries, nodes, resumable, theme, resume, null);
    }

    public DialogueDefinition(TbId id, int format, TbId defaultSpeaker, List<Entry> entries, Map<String, Node> nodes, boolean resumable, TbId theme) {
        this(id, format, defaultSpeaker, entries, nodes, resumable, theme, null);
    }

    public DialogueDefinition(TbId id, int format, TbId defaultSpeaker, List<Entry> entries, Map<String, Node> nodes, boolean resumable, TbId theme,
            ResumeSettings resume, List<TbId> cast) {
        this(id, format, defaultSpeaker, entries, nodes, resumable, theme, resume, cast, null, null);
    }

    public boolean endsOnDamage(boolean otherwise) {
        return endOnDamage == null ? otherwise : endOnDamage;
    }

    public Optional<Node> node(String nodeId) {
        return Optional.ofNullable(nodes.get(nodeId));
    }

    public String contentRef(String node, String key) {
        return id + "#" + node + ":" + key;
    }

    public String entryRef(Entry entry) {
        return contentRef("@entry", entry.key());
    }
}
