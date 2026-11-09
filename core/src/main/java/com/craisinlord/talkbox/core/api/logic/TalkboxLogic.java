package com.craisinlord.talkbox.core.api.logic;

import com.craisinlord.talkbox.core.addon.NestedLogic;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.google.gson.JsonElement;

public final class TalkboxLogic {
    private TalkboxLogic() {}

    public static TalkboxCondition parseCondition(JsonElement json, ParseContext context) throws ContentException {
        return NestedLogic.condition(json, context);
    }

    public static TalkboxAction parseActions(JsonElement json, ParseContext context) throws ContentException {
        return NestedLogic.actions(json, context);
    }
}
