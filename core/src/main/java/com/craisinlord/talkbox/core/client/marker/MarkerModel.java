package com.craisinlord.talkbox.core.client.marker;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.core.net.message.MarkerUpdate;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class MarkerModel implements MarkerLookup {
    private final Map<Integer, MarkerKind> byEntity = new HashMap<>();
    private final Map<TbId, MarkerKind> byNpc = new HashMap<>();
    private final Map<String, MarkerKind> byBlock = new HashMap<>();
    private int revision;

    @Override
    public MarkerKind forBlock(String blockHandle) {
        return blockHandle == null ? MarkerKind.NONE : byBlock.getOrDefault(blockHandle, MarkerKind.NONE);
    }

    @Override
    public Map<Integer, MarkerKind> entityMarkers() {
        return Collections.unmodifiableMap(byEntity);
    }

    @Override
    public Map<String, MarkerKind> blockMarkers() {
        return Collections.unmodifiableMap(byBlock);
    }

    public void apply(MarkerUpdate update) {
        for (MarkerUpdate.Entry entry : update.entries()) {
            if (entry.target() instanceof MarkerUpdate.EntityTarget entity) {
                put(byEntity, entity.entityHandle(), entry.kind());
            } else if (entry.target() instanceof MarkerUpdate.NpcTarget npc) {
                put(byNpc, npc.npcId(), entry.kind());
            } else if (entry.target() instanceof MarkerUpdate.BlockTarget block) {
                put(byBlock, block.blockHandle(), entry.kind());
            }
        }
        revision++;
    }

    public void clear() {
        byEntity.clear();
        byNpc.clear();
        byBlock.clear();
        revision++;
    }

    @Override
    public MarkerKind markerFor(int entityHandle, TbId npcId) {
        MarkerKind entity = byEntity.get(entityHandle);
        if (entity != null) {
            return entity;
        }
        return forNpc(npcId);
    }

    @Override
    public MarkerKind forEntity(int entityHandle) {
        return byEntity.getOrDefault(entityHandle, MarkerKind.NONE);
    }

    @Override
    public MarkerKind forNpc(TbId npcId) {
        return npcId == null ? MarkerKind.NONE : byNpc.getOrDefault(npcId, MarkerKind.NONE);
    }

    @Override
    public int size() {
        return byEntity.size() + byNpc.size() + byBlock.size();
    }

    @Override
    public int revision() {
        return revision;
    }

    private static <K> void put(Map<K, MarkerKind> map, K key, MarkerKind kind) {
        if (kind == MarkerKind.NONE) {
            map.remove(key);
        } else {
            map.put(key, kind);
        }
    }
}
