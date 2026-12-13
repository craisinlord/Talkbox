package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.client.npc.NpcLookModel;
import com.craisinlord.talkbox.core.net.message.NpcLookMessage;
import com.craisinlord.talkbox.core.npc.NpcLook;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.text.McText;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class NpcLookSync {
    private final Map<String, Entity> styled = new HashMap<>();
    private final Map<String, PlateName> names = new HashMap<>();

    private static final class PlateName {
        private String json;
        private Component shown;
        private Component original;
        private boolean originalVisible;
        private boolean visible;
    }

    public void sync(NpcLookModel model) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            clear();
            return;
        }
        Iterator<Map.Entry<String, Entity>> entries = styled.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<String, Entity> entry = entries.next();
            if (entry.getValue().isRemoved() || model.look(entry.getKey()).isEmpty()) {
                restore(entry.getKey(), entry.getValue());
                entries.remove();
            }
        }
        for (NpcLookMessage message : model.all()) {
            Entity entity = level.getEntity(message.npc().networkId());
            String handle = message.npc().handle();
            if (entity == null || !entity.getStringUUID().equals(handle)) {
                continue;
            }
            styled.put(handle, entity);
            if (entity instanceof TalkboxNpcEntity npc) {
                npc.setClientLook(message.look());
            } else if (entity instanceof LivingEntity living) {
                rename(handle, living, message.look());
            }
        }
    }

    public void clear() {
        styled.clear();
        names.clear();
    }

    private void rename(String handle, LivingEntity living, NpcLook look) {
        PlateName name = names.computeIfAbsent(handle, key -> new PlateName());
        if (name.shown == null || !Objects.equals(living.getCustomName(), name.shown)) {
            name.original = living.getCustomName();
            name.originalVisible = living.isCustomNameVisible();
        }
        if (!look.nameJson().equals(name.json) || look.nameplateVisible() != name.visible) {
            name.json = look.nameJson();
            name.setVisible(look.nameplateVisible());
            name.shown = McText.parse(look.nameJson(), living.level().registryAccess());
        }
        if (!Objects.equals(living.getCustomName(), name.shown)) {
            living.setCustomName(name.shown);
        }
        if (living.isCustomNameVisible() != name.visible) {
            living.setCustomNameVisible(name.visible);
        }
    }

    private void restore(String handle, Entity entity) {
        PlateName name = names.remove(handle);
        if (entity.isRemoved()) {
            return;
        }
        if (entity instanceof TalkboxNpcEntity npc) {
            npc.setClientLook(null);
        } else if (name != null && Objects.equals(entity.getCustomName(), name.shown)) {
            entity.setCustomName(name.original);
            entity.setCustomNameVisible(name.originalVisible);
        }
    }
}
