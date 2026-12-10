package com.craisinlord.talkbox.compat.sable;

import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

final class ShipControls {
    private static final float WHEEL_ANGLE = 90f;
    private static final int FULL_SIGNAL = 15;

    private final List<BlockPos> wheels = new ArrayList<>();
    private final List<BlockPos> throttles = new ArrayList<>();
    private Vec3 forward;

    static ShipControls find(ServerLevel level, SubLevel ship) {
        ShipControls controls = new ShipControls();
        BoundingBox3ic box = ship.getPlot().getBoundingBox();
        for (int cx = box.minX() >> 4; cx <= box.maxX() >> 4; cx++) {
            for (int cz = box.minZ() >> 4; cz <= box.maxZ() >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof SteeringWheelBlockEntity) {
                        controls.wheels.add(entity.getBlockPos());
                        if (controls.forward == null) {
                            controls.forward = facing(entity.getBlockState());
                        }
                    } else if (entity instanceof ThrottleLeverBlockEntity) {
                        controls.throttles.add(entity.getBlockPos());
                    }
                }
            }
        }
        return controls;
    }

    private static Vec3 facing(BlockState state) {
        Direction direction = null;
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            direction = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        } else if (state.hasProperty(BlockStateProperties.FACING)) {
            direction = state.getValue(BlockStateProperties.FACING);
        }
        if (direction == null || direction.getAxis() == Direction.Axis.Y) {
            return null;
        }
        Direction ahead = direction.getOpposite();
        return new Vec3(ahead.getStepX(), 0, ahead.getStepZ());
    }

    Vec3 forward() {
        return forward;
    }

    BlockPos helm() {
        return wheels.isEmpty() ? (throttles.isEmpty() ? null : throttles.get(0)) : wheels.get(0);
    }

    int wheelCount() {
        return wheels.size();
    }

    int throttleCount() {
        return throttles.size();
    }

    void take(ServerLevel level) {
        for (BlockPos pos : wheels) {
            if (level.getBlockEntity(pos) instanceof SteeringWheelBlockEntity wheel) {
                wheel.startHolding();
            }
        }
    }

    void drive(ServerLevel level, double throttle, double steer) {
        int signal = (int) Math.round(Math.max(0, Math.min(1, throttle)) * FULL_SIGNAL);
        for (BlockPos pos : throttles) {
            if (level.getBlockEntity(pos) instanceof ThrottleLeverBlockEntity lever && lever.getState() != signal) {
                lever.setSignal(signal);
            }
        }
        for (BlockPos pos : wheels) {
            if (level.getBlockEntity(pos) instanceof SteeringWheelBlockEntity wheel) {
                wheel.updateTargetAngle((float) (steer * WHEEL_ANGLE));
            }
        }
    }

    void letGo(ServerLevel level) {
        drive(level, 0, 0);
        for (BlockPos pos : wheels) {
            if (level.getBlockEntity(pos) instanceof SteeringWheelBlockEntity wheel) {
                wheel.stopHolding();
            }
        }
    }
}
