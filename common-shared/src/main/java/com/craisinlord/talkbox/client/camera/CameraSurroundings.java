package com.craisinlord.talkbox.client.camera;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.entity.NpcModels;
import com.craisinlord.talkbox.core.client.camera.CameraBody;
import com.craisinlord.talkbox.core.client.camera.SightLines;
import com.craisinlord.talkbox.core.sequence.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class CameraSurroundings {
    private CameraSurroundings() {}

    public static SightLines sight(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return SightLines.OPEN;
        }
        return (from, to) -> clearFraction(minecraft, player, from, to);
    }

    public static float aspect(Minecraft minecraft) {
        float height = Math.max(1, minecraft.getWindow().getHeight());
        return minecraft.getWindow().getWidth() / height;
    }

    public static CameraBody body(Entity entity, float partialTick) {
        NpcModels models = TalkboxClient.state().models();
        return new CameraBody(of(entity.getEyePosition(partialTick).add(0.0, models.eyeHeight(entity) - entity.getEyeHeight(), 0.0)),
                models.width(entity), models.height(entity));
    }

    public static Vec3 of(net.minecraft.world.phys.Vec3 position) {
        return new Vec3(position.x, position.y, position.z);
    }

    private static double clearFraction(Minecraft minecraft, LocalPlayer player, Vec3 from, Vec3 to) {
        double distance = from.distanceTo(to);
        if (distance < 1.0e-4) {
            return 1.0;
        }
        BlockHitResult hit = minecraft.level.clip(new ClipContext(to(from), to(to), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? 1.0 : Math.min(1.0, of(hit.getLocation()).distanceTo(from) / distance);
    }

    private static net.minecraft.world.phys.Vec3 to(Vec3 position) {
        return new net.minecraft.world.phys.Vec3(position.x(), position.y(), position.z());
    }
}
