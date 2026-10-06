package com.craisinlord.talkbox.core.load.source;

import com.craisinlord.talkbox.core.api.ContentProblems;
import java.util.List;

public interface ContentSource {
    String name();

    List<ContentFile> files(ContentProblems problems);
}
