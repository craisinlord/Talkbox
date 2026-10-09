package com.craisinlord.talkbox.client.world;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.entity.NpcBodyRenderer;
import com.craisinlord.talkbox.client.entity.NpcLabelRenderer;
import com.craisinlord.talkbox.client.entity.NpcPose;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.server.BlockHandles;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.core.util.SmallCache;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class WorldAnchors {
    private static final SmallCache<String, Optional<BlockLocation>> BLOCKS = new SmallCache<>(512, BlockHandles::parse);
    public static final double BLOCK_CENTER = 0.5;
    public static final double BLOCK_TOP = 1.15;
    public static final double ENTITY_GAP = 0.35;
    public static final double NAMED_GAP = 0.6;
    public static final double TALKING_GAP = 0.12;

    private WorldAnchors() {}

    public static Optional<Vec3> head(ClientLevel level, NpcHandle handle, float partialTick) {
        if (level == null || handle == null) {
            return Optional.empty();
        }
        if (handle.kind() == NpcHandle.Kind.ENTITY && handle.networkId() >= 0) {
            Entity entity = level.getEntity(handle.networkId());
            return entity == null ? Optional.empty() : Optional.of(entityHead(entity, partialTick));
        }
        if (handle.kind() == NpcHandle.Kind.BLOCK) {
            return blockTop(level, handle.handle());
        }
        return Optional.empty();
    }

    public static Optional<Vec3> talkingHead(ClientLevel level, NpcHandle handle, float partialTick) {
        Entity entity = entity(level, handle);
        if (!(entity instanceof TalkboxNpcEntity)) {
            return head(level, handle, partialTick);
        }
        double top = plateHeight(entity) - NpcLabelRenderer.LABEL_OFFSET + TALKING_GAP;
        return Optional.of(entity.getPosition(partialTick).add(0.0, top, 0.0));
    }

    public static Vec3 entityHead(Entity entity, float partialTick) {
        if (entity instanceof TalkboxNpcEntity) {
            return entity.getPosition(partialTick).add(0.0, plateHeight(entity), 0.0);
        }
        return markerAnchor(entity, partialTick);
    }

    public static Vec3 markerAnchor(Entity entity, float partialTick) {
        double gap = entity.shouldShowName() ? NAMED_GAP : ENTITY_GAP;
        return entity.getPosition(partialTick).add(0.0, entity.getBbHeight() + gap, 0.0);
    }

    public static Entity entity(ClientLevel level, NpcHandle handle) {
        if (level == null || handle == null || handle.kind() != NpcHandle.Kind.ENTITY || handle.networkId() < 0) {
            return null;
        }
        Entity entity = level.getEntity(handle.networkId());
        return entity != null && entity.getStringUUID().equals(handle.handle()) ? entity : null;
    }

    public static Optional<Vec3> plate(ClientLevel level, NpcHandle handle, float partialTick) {
        if (level != null && handle != null && handle.kind() == NpcHandle.Kind.BLOCK) {
            return blockTop(level, handle.handle());
        }
        Entity entity = entity(level, handle);
        return entity == null ? Optional.empty() : Optional.of(entity.getPosition(partialTick).add(0.0, plateHeight(entity), 0.0));
    }

    public static double plateHeight(Entity entity) {
        if (!(entity instanceof TalkboxNpcEntity npc)) {
            return entity.getBbHeight() + (entity.hasCustomName() || entity.shouldShowName() ? NAMED_GAP : ENTITY_GAP);
        }
        NpcModelDefinition model = TalkboxClient.state().models().modelOf(npc);
        if (model != null) {
            return TalkboxClient.state().models().labelHeight(npc, model) + NpcLabelRenderer.LABEL_OFFSET;
        }
        Entity disguise = TalkboxClient.state().disguises().dummyFor(npc);
        if (disguise != null) {
            return TalkboxClient.state().models().disguiseLabelHeight(npc, disguise) + NpcLabelRenderer.LABEL_OFFSET;
        }
        boolean asleep = NpcPose.parse(npc.effectivePose()) == NpcPose.SLEEP;
        return (asleep ? NpcBodyRenderer.SLEEP_LABEL_HEIGHT : npc.getBbHeight()) + NpcLabelRenderer.LABEL_OFFSET;
    }

    public static Optional<Vec3> blockTop(ClientLevel level, String blockHandle) {
        Optional<BlockLocation> parsed = BLOCKS.get(blockHandle);
        if (parsed.isEmpty() || !parsed.get().dimension().equals(McIds.dimension(level))) {
            return Optional.empty();
        }
        BlockLocation location = parsed.get();
        return Optional.of(new Vec3(location.x() + BLOCK_CENTER, location.y() + BLOCK_TOP, location.z() + BLOCK_CENTER));
    }
}
