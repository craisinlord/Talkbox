package com.craisinlord.talkbox.mc.binding;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class AutoBinder {
    private static final int SCAN_TICKS = 20;

    private final TalkboxRuntime runtime;
    private int countdown;
    private AutoBinds typesFrom = AutoBinds.EMPTY;
    private Set<EntityType<?>> types = Set.of();

    public AutoBinder(TalkboxRuntime runtime) {
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    public void tick(MinecraftServer server) {
        if (--countdown > 0) {
            return;
        }
        countdown = SCAN_TICKS;
        AutoBinds binds = runtime.autoBinds();
        if (binds.isEmpty()) {
            return;
        }
        if (binds != typesFrom) {
            typesFrom = binds;
            types = resolve(binds);
        }
        if (types.isEmpty()) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            List<LivingEntity> candidates = new ArrayList<>();
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof LivingEntity living && types.contains(entity.getType()) && !(entity instanceof Player)) {
                    candidates.add(living);
                }
            }
            candidates.forEach(living -> bind(binds, living));
        }
    }

    private static Set<EntityType<?>> resolve(AutoBinds binds) {
        Set<EntityType<?>> resolved = new HashSet<>();
        for (TbId id : binds.types()) {
            BuiltInRegistries.ENTITY_TYPE.getOptional(McIds.toLocation(id)).ifPresent(resolved::add);
        }
        return resolved;
    }

    public static Optional<TbId> match(AutoBinds binds, Entity entity) {
        if (binds.isEmpty() || !(entity instanceof LivingEntity) || entity instanceof Player) {
            return Optional.empty();
        }
        Component name = entity.getCustomName();
        return binds.match(type(entity), entity.entityTags(), name == null ? null : name.getString());
    }

    private void bind(AutoBinds binds, LivingEntity entity) {
        if (entity.isRemoved() || runtime.bindings().get(entity).isPresent()) {
            return;
        }
        Optional<TbId> npc = match(binds, entity);
        if (npc.isPresent() && runtime.bindings().set(entity, npc.get())) {
            runtime.safely("onEntityBindingChanged", hooks -> hooks.onEntityBindingChanged(entity.getStringUUID(), npc.get()));
        }
    }

    private static TbId type(Entity entity) {
        return McIds.fromLocation(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
    }
}
