package com.craisinlord.talkbox.client.cinematic;

import com.craisinlord.talkbox.core.client.camera.CameraBody;
import com.craisinlord.talkbox.core.client.camera.SightLines;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;
import com.craisinlord.talkbox.core.sequence.client.CinematicFrame;
import com.craisinlord.talkbox.core.sequence.client.CinematicView;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import java.util.Optional;
import com.craisinlord.talkbox.client.camera.CameraSurroundings;
import com.craisinlord.talkbox.client.platform.McCamera;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;

public final class McCinematicView implements CinematicView {
    public static final double OWN_BODY_MARGIN = 1.5;

    private CinematicFrame frame = CinematicFrame.INACTIVE;
    private float partialTick;

    public void setPartialTick(float partialTick) {
        this.partialTick = partialTick;
    }

    public CinematicFrame frame() {
        return frame;
    }

    public boolean active() {
        return frame.active();
    }

    public boolean controlsCamera() {
        return frame.active() && frame.controlsCamera();
    }

    public boolean locksPlayer() {
        return frame.active() && frame.lockPlayer();
    }

    public boolean hidesHud() {
        return frame.active() && frame.hideHud();
    }

    public boolean hidesHand() {
        return frame.active() && (frame.controlsCamera() || frame.hideHud() || frame.letterbox() > 0f);
    }

    public boolean nearOwnBody(double x, double y, double z) {
        return nearOwnBody(x, y, z, OWN_BODY_MARGIN);
    }

    public boolean nearOwnBody(double x, double y, double z, double margin) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && player.getBoundingBox().inflate(margin).contains(x, y, z);
    }

    public boolean shakes() {
        return frame.active() && (frame.shakeYaw() != 0f || frame.shakePitch() != 0f);
    }

    public void reset() {
        frame = CinematicFrame.INACTIVE;
    }

    @Override
    public void begin(SequenceStart start) {
        frame = CinematicFrame.INACTIVE;
    }

    @Override
    public void present(CinematicFrame next) {
        frame = next == null ? CinematicFrame.INACTIVE : next;
    }

    @Override
    public void end(SequenceEnd.Reason reason) {
        frame = CinematicFrame.INACTIVE;
    }

    @Override
    public Optional<Vec3> entityPosition(int networkId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return Optional.empty();
        }
        Entity entity = minecraft.level.getEntity(networkId);
        return entity == null ? Optional.empty() : Optional.of(CameraSurroundings.of(entity.getPosition(partialTick)));
    }

    @Override
    public Vec3 playerPosition() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? Vec3.ZERO : CameraSurroundings.of(player.getPosition(partialTick));
    }

    @Override
    public CameraPose currentCamera() {
        Camera camera = McCamera.main();
        if (!camera.isInitialized()) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return new CameraPose(Vec3.ZERO, 0f, 0f, Float.NaN);
            }
            return new CameraPose(CameraSurroundings.of(player.getEyePosition(partialTick)), player.getYRot(), player.getXRot(), Float.NaN);
        }
        return new CameraPose(CameraSurroundings.of(camera.position()), camera.yRot(), camera.xRot(), Float.NaN);
    }

    @Override
    public Optional<CameraBody> entityBody(int networkId) {
        Minecraft minecraft = Minecraft.getInstance();
        Entity entity = minecraft.level == null ? null : minecraft.level.getEntity(networkId);
        return entity == null ? Optional.empty() : Optional.of(CameraSurroundings.body(entity, partialTick));
    }

    @Override
    public CameraBody playerBody() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? CinematicView.super.playerBody() : CameraSurroundings.body(player, partialTick);
    }

    @Override
    public float normalFov() {
        return Minecraft.getInstance().options.fov().get();
    }

    @Override
    public float aspect() {
        return CameraSurroundings.aspect(Minecraft.getInstance());
    }

    @Override
    public SightLines sight() {
        return CameraSurroundings.sight(Minecraft.getInstance());
    }
}
