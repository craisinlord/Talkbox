package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.LivingEntity;

public final class FabricBindingStore implements NpcBindingStore {
    private final AttachmentType<String> attachment;

    public FabricBindingStore(AttachmentType<String> attachment) {
        this.attachment = attachment;
    }

    @Override
    public Optional<String> read(LivingEntity entity) {
        String value = ((AttachmentTarget) entity).getAttached(attachment);
        return value == null || value.isEmpty() ? Optional.empty() : Optional.of(value);
    }

    @Override
    public void write(LivingEntity entity, String npcId) {
        ((AttachmentTarget) entity).setAttached(attachment, npcId);
    }

    @Override
    public void remove(LivingEntity entity) {
        ((AttachmentTarget) entity).removeAttached(attachment);
    }
}
