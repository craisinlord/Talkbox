package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.MusicMode;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StepRun {
    UUID player();

    SequenceStage stage();

    Vec3 position(Anchor anchor);

    Optional<NpcHandle> npc(String alias);

    int ticks(double seconds);

    void moving(String alias, Vec3 target);

    default void dialogue(TbId dialogue, String node, String speaker) {}

    default void pose(NpcHandle npc, String pose) {
        stage().poseNpc(npc, pose);
    }

    void music(MusicMode mode, TbId track, int fadeTicks, float volume);

    void actions(List<Action> actions);

    void startAddon();

    void skipAddon();
}
