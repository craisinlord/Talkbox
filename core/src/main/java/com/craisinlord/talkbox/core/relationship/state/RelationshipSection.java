package com.craisinlord.talkbox.core.relationship.state;

import com.craisinlord.talkbox.core.state.store.StateSection;

public final class RelationshipSection {
    public static final String KEY = "relationships";
    public static final int SCHEMA = RelationshipStateCodec.SCHEMA;
    public static final StateSection<RelationshipState> SECTION =
            StateSection.of(KEY, RelationshipState::new, RelationshipStateCodec::decode, RelationshipStateCodec::encode);

    private RelationshipSection() {}
}
