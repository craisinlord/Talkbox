package com.craisinlord.talkbox.core.api.logic;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;

public interface TalkboxActionContext extends TalkboxContext {
    void setVariable(String name, Value value);

    void removeVariable(String name);

    void giveItem(TbId item, int count, boolean toast);

    int takeItems(TbId item, int count);

    void playSound(TbId sound, float volume, float pitch);

    void runCommand(String command, boolean asPlayer);

    boolean startQuest(TbId quest);
}
