package com.craisinlord.talkbox.mc.binding;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class NpcBindings {
    private static final int MAX_PARSED = 4096;

    private final NpcBindingStore store;
    private final Map<String, Optional<TbId>> parsed = new ConcurrentHashMap<>();

    public NpcBindings(NpcBindingStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    public Optional<TbId> get(Entity entity) {
        if (entity instanceof TalkboxNpcEntity npc) {
            return parse(npc.npcId());
        }
        if (entity instanceof LivingEntity living) {
            return store.read(living).flatMap(this::parse);
        }
        return Optional.empty();
    }

    public boolean set(Entity entity, TbId npc) {
        Objects.requireNonNull(npc, "npc");
        if (entity instanceof TalkboxNpcEntity talkboxNpc) {
            talkboxNpc.setNpcId(npc.toString());
            return true;
        }
        if (entity instanceof LivingEntity living) {
            store.write(living, npc.toString());
            return true;
        }
        return false;
    }

    public boolean clear(Entity entity) {
        if (entity instanceof TalkboxNpcEntity talkboxNpc) {
            boolean had = !talkboxNpc.npcId().isEmpty();
            talkboxNpc.setNpcId("");
            return had;
        }
        if (entity instanceof LivingEntity living) {
            boolean had = store.read(living).isPresent();
            store.remove(living);
            return had;
        }
        return false;
    }

    public Optional<NpcHandle> handle(Entity entity) {
        return get(entity).map(npc -> NpcHandle.entity(npc, entity.getStringUUID(), entity.getId()));
    }

    private Optional<TbId> parse(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Optional.empty();
        }
        Optional<TbId> known = parsed.get(raw);
        if (known == null) {
            known = Optional.ofNullable(TbId.tryParse(raw, TbId.DEFAULT_NAMESPACE));
            if (parsed.size() >= MAX_PARSED) {
                parsed.clear();
            }
            parsed.put(raw, known);
        }
        return known;
    }
}
