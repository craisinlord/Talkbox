package com.craisinlord.talkbox.mc.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.respawn.NpcDeath;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class NpcDeaths {
    private record Dying(LivingEntity entity, NpcDeath death) {}

    private final TalkboxRuntime runtime;
    private final List<Dying> dying = new ArrayList<>();

    public NpcDeaths(TalkboxRuntime runtime) {
        this.runtime = runtime;
    }

    public static boolean keepsEquipment(LivingEntity entity, DamageSource source) {
        return !(entity instanceof Player) && Talkbox.isInitialized() && Talkbox.runtime().keepsEquipment(entity, isDeliberate(source));
    }

    public void add(LivingEntity entity, NpcHandle npc, DamageSource source) {
        UUID killer = source != null && source.getEntity() instanceof ServerPlayer player ? player.getUUID() : null;
        TbId dimension = McIds.dimension(entity.level());
        dying.add(new Dying(entity, new NpcDeath(npc, new Vec3(entity.getX(), entity.getY(), entity.getZ()), dimension, isDeliberate(source),
                source != null && source.is(DamageTypes.FELL_OUT_OF_WORLD), killer, () -> NpcRespawner.snapshot(entity, runtime.log()))));
    }

    public void tick() {
        if (dying.isEmpty()) {
            return;
        }
        List<Dying> current = List.copyOf(dying);
        dying.clear();
        for (Dying each : current) {
            if (each.entity().isDeadOrDying() || each.entity().isRemoved()) {
                runtime.npcDied(each.death());
            }
        }
    }

    public void clear() {
        dying.clear();
    }

    private static boolean isDeliberate(DamageSource source) {
        return source != null && source.is(DamageTypes.GENERIC_KILL);
    }
}
