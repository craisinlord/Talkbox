package com.craisinlord.talkbox.core.criterion;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Locale;

public enum CriterionType {
    TALKED_TO(List.of(CriterionFilter.NPC, CriterionFilter.DIALOGUE)),
    NODE_REACHED(List.of(CriterionFilter.DIALOGUE, CriterionFilter.NODE, CriterionFilter.NPC)),
    QUEST_COMPLETED(List.of(CriterionFilter.QUEST)),
    FLAG_SET(List.of(CriterionFilter.FLAG, CriterionFilter.VALUE, CriterionFilter.NPC));

    private final List<String> fields;

    CriterionType(List<String> fields) {
        this.fields = fields;
    }

    public String path() {
        return name().toLowerCase(Locale.ROOT);
    }

    public TbId id() {
        return TbId.talkbox(path());
    }

    public List<String> fields() {
        return fields;
    }
}
