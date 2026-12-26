package com.craisinlord.talkbox.core.platform;

import com.craisinlord.talkbox.core.ability.NpcAbilities;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.server.HeldItem;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.criterion.CriterionEvent;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.respawn.RespawnRequest;
import com.craisinlord.talkbox.core.respawn.RespawnResult;
import com.craisinlord.talkbox.core.sequence.server.LoggingSequenceStage;
import com.craisinlord.talkbox.core.sequence.server.SequenceStage;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.wand.WandTarget;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.world.PieceFrame;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ServerPlatform {
    void send(UUID player, byte[] frame);

    default boolean onServerThread() {
        return true;
    }

    Collection<UUID> onlinePlayers();

    boolean isOnline(UUID player);

    Optional<String> playerName(UUID player);

    boolean hasPermission(UUID player, TalkboxPermission permission);

    boolean isSingleplayerHost(UUID player);

    WorldView worldView(UUID player, NpcHandle npc);

    WorldEffects worldEffects(UUID player, NpcHandle npc);

    Optional<NpcHandle> resolveNpc(String handle);

    double distanceTo(UUID player, NpcHandle npc);

    void setNpcTalking(NpcHandle npc, UUID player, boolean talking);

    default void applyNpcPresentation(NpcHandle npc, String displayNameJson, String titleJson, NpcDefinition.Appearance appearance) {}

    default void clearNpcPresentation(NpcHandle npc, String displayNameJson) {}

    default void applyNpcAbilities(NpcHandle npc, NpcAbilities abilities) {}

    default void protectNpc(NpcHandle npc, boolean invulnerable, boolean persistent) {}

    default void unprotectNpc(NpcHandle npc) {}

    default RespawnResult respawnNpc(RespawnRequest request) {
        return RespawnResult.NOT_LOADED;
    }

    default int npcLife(NpcHandle npc) {
        return 0;
    }

    default void setNpcLife(NpcHandle npc, int life) {}

    default void removeNpc(NpcHandle npc) {}

    default void showNpcEquipment(UUID player, NpcHandle npc, Map<String, ItemStackSpec> equipment) {}

    default void refreshNpcTracking(UUID player) {}

    default Optional<HeldItem> heldItem(UUID player) {
        return Optional.empty();
    }

    default SequenceStage sequenceStage() {
        return new LoggingSequenceStage(log());
    }

    default MotionStage motionStage() {
        return MotionStage.wrap(sequenceStage());
    }

    default CombatStage combatStage() {
        return CombatStage.NONE;
    }

    default BuildStage buildStage() {
        return BuildStage.NONE;
    }

    default void sendChat(UUID player, List<ChatLine> lines) {
        for (ChatLine line : lines) {
            log().info(line.text());
        }
    }

    default void useWand(UUID player, WandTarget target, TbId npcOrNull) {}

    default void fireCriterion(UUID player, CriterionEvent event) {}

    default boolean structureExists(String selector) {
        return true;
    }

    default List<PieceFrame> piecesAt(UUID player) {
        return List.of();
    }

    default Optional<String> datapackOf(String category, TbId id) {
        return Optional.empty();
    }

    default Optional<Village> villageAt(UUID player) {
        return Optional.empty();
    }

    default Optional<Village> villageOf(NpcHandle npc) {
        return Optional.empty();
    }

    record Summoned(boolean ok, String message) {}

    record Spot(double x, double y, double z, String dimension, boolean hasBlock, int blockX, int blockY, int blockZ) {}

    default Optional<Spot> spotOf(UUID player) {
        return Optional.empty();
    }

    default Summoned summonNpc(UUID player, TbId npc) {
        return new Summoned(false, "NPCs cannot be summoned here");
    }

    default boolean askToOpen(String address) {
        return false;
    }

    default Path worldDatapacksFolder() {
        return null;
    }

    long gameTime();

    Path worldDataRoot();

    Path gameDirectory();

    Path configDirectory();

    void runOnServerThread(Runnable task);

    TbLog log();
}
