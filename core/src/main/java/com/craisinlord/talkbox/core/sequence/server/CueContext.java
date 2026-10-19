package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;

public interface CueContext {
    WireAnchor anchor(Anchor anchor);

    TextPacker texts();

    int barrier();
}
