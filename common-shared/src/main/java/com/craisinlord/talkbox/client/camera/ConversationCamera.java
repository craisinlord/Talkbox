package com.craisinlord.talkbox.client.camera;

import com.craisinlord.talkbox.client.entity.NpcFacingSync;
import com.craisinlord.talkbox.core.client.camera.CameraBody;
import com.craisinlord.talkbox.core.client.camera.CameraOrder;
import com.craisinlord.talkbox.core.client.camera.CameraSettings;
import com.craisinlord.talkbox.core.client.camera.ConversationRig;
import com.craisinlord.talkbox.core.client.camera.RigFrame;
import com.craisinlord.talkbox.core.client.camera.RigInput;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

public final class ConversationCamera {
    public static final double OWN_BODY_MARGIN = 0.25;

    private final Supplier<CameraSettings> settings;
    private final LongSupplier clock;
    private final ConversationRig rig = new ConversationRig();
    private CameraPose pose;
    private float roll;
    private int targetId;

    public ConversationCamera(Supplier<CameraSettings> settings, LongSupplier clock) {
        this.settings = settings;
        this.clock = clock;
    }

    public void focus(int entityNetworkId, CameraOrder order) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        targetId = entityNetworkId;
        rig.focus(clock.getAsLong(), player.getYRot(), player.getXRot(), settings.get(), order);
    }

    public void release() {
        if (Minecraft.getInstance().player == null) {
            reset();
            return;
        }
        rig.release(clock.getAsLong());
    }

    public void releaseImmediately() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (rig.movesPlayer() && player != null) {
            turn(player, rig.originalYaw(), rig.originalPitch());
        }
        reset();
    }

    public boolean locksLook() {
        return rig.active();
    }

    public CameraPose pose() {
        return pose;
    }

    public float roll() {
        return roll;
    }

    public void onFrame(float partialTick) {
        pose = null;
        roll = 0f;
        if (!rig.active()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            reset();
            return;
        }
        RigFrame frame = rig.frame(input(minecraft, player, partialTick));
        if (!frame.turnsPlayer()) {
            return;
        }
        turn(player, frame.yaw(), frame.pitch());
        roll = frame.roll();
        if (frame.movesCamera()) {
            pose = frame.pose();
            standBy(minecraft, player, frame.yaw());
        }
    }

    public double applyFov(double original) {
        return rig.applyFov(original);
    }

    private RigInput input(Minecraft minecraft, LocalPlayer player, float partialTick) {
        Entity target = minecraft.level.getEntity(targetId);
        CameraBody body = target == null ? null : CameraSurroundings.body(target, partialTick);
        return new RigInput(clock.getAsLong(), CameraSurroundings.of(player.getEyePosition(partialTick)), body == null ? null : body.eye(),
                body == null ? 0f : (float) body.width(), body == null ? 0f : (float) body.height(), minecraft.options.fov().get(),
                minecraft.options.fovEffectScale().get().floatValue(), CameraSurroundings.aspect(minecraft),
                CameraSurroundings.sight(minecraft), player.getBbWidth(), player.getBbHeight());
    }

    private static void standBy(Minecraft minecraft, LocalPlayer player, float yaw) {
        player.yHeadRot = yaw;
        player.yHeadRotO = yaw;
        player.yBodyRot = yaw;
        player.yBodyRotO = yaw;
        if (minecraft.isPaused()) {
            NpcFacingSync.restLegs(player);
        }
    }

    private static void turn(LocalPlayer player, float yaw, float pitch) {
        player.setYRot(yaw);
        player.yRotO = yaw;
        player.setXRot(pitch);
        player.xRotO = pitch;
    }

    private void reset() {
        rig.reset();
        pose = null;
        roll = 0f;
    }
}
