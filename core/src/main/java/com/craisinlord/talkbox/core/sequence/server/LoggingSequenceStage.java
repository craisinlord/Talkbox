package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Optional;
import java.util.UUID;

public final class LoggingSequenceStage implements SequenceStage {
    private final TbLog log;

    public LoggingSequenceStage(TbLog log) {
        this.log = log == null ? TbLog.SILENT : log;
    }

    @Override
    public Vec3 playerPosition(UUID player) {
        return Vec3.ZERO;
    }

    @Override
    public Optional<Vec3> npcPosition(NpcHandle npc) {
        return Optional.empty();
    }

    @Override
    public void moveNpc(NpcHandle npc, Vec3 target, double speed) {
        log.debug("Talkbox sequence stage: move " + npc.npc() + " to " + target + " ignored (no stage adapter)");
    }

    @Override
    public void teleportNpc(NpcHandle npc, Vec3 target) {
        log.debug("Talkbox sequence stage: teleport " + npc.npc() + " to " + target + " ignored (no stage adapter)");
    }

    @Override
    public void lookNpc(NpcHandle npc, Vec3 point) {
        log.debug("Talkbox sequence stage: look " + npc.npc() + " at " + point + " ignored (no stage adapter)");
    }

    @Override
    public void gesture(NpcHandle npc, String gesture) {
        log.debug("Talkbox sequence stage: gesture " + gesture + " by " + npc.npc() + " ignored (no stage adapter)");
    }

    @Override
    public void emote(NpcHandle npc, String emote, int ticks) {
        log.debug("Talkbox sequence stage: emote " + emote + " by " + npc.npc() + " ignored (no stage adapter)");
    }

    @Override
    public void particles(UUID viewer, TbId particle, Vec3 at, int count, Vec3 spread, double speed) {
        log.debug("Talkbox sequence stage: particles " + particle + " ignored (no stage adapter)");
    }

    @Override
    public void sound(UUID player, TbId sound, Vec3 at, float volume, float pitch) {
        log.debug("Talkbox sequence stage: sound " + sound + " ignored (no stage adapter)");
    }

    @Override
    public void lockPlayer(UUID player, boolean locked) {
        log.debug("Talkbox sequence stage: lock " + player + " = " + locked + " ignored (no stage adapter)");
    }
}
