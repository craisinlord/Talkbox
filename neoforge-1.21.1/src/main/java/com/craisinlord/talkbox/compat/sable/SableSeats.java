package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.compat.create.CreateSeats;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class SableSeats implements AbilityHooks.Seats {
    private final MethodHandle container;
    private final MethodHandle subLevels;

    SableSeats() throws ReflectiveOperationException {
        Class<?> type = Class.forName("dev.ryanhcode.sable.api.sublevel.SubLevelContainer");
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        container = lookup.findStatic(type, "getContainer", MethodType.methodType(type, Level.class));
        subLevels = lookup.findVirtual(type, "getAllSubLevels", MethodType.methodType(List.class));
    }

    @Override
    public boolean board(LivingEntity rider, Vec3 near, double radius) {
        if (!(rider.level() instanceof ServerLevel level)) {
            return false;
        }
        try {
            Object found = call(container, level);
            if (found == null) {
                return false;
            }
            BlockPos bestSeat = null;
            double best = radius * radius;
            for (Object subLevel : (List<?>) call(subLevels, found)) {
                Object pose = subLevel.getClass().getMethod("logicalPose").invoke(subLevel);
                Vec3 local = (Vec3) pose.getClass().getMethod("transformPositionInverse", Vec3.class).invoke(pose, near);
                Optional<BlockPos> seat = CreateSeats.seatBlock(level, local, radius);
                if (seat.isPresent()) {
                    double distance = Vec3.atCenterOf(seat.get()).distanceToSqr(local);
                    if (distance <= best) {
                        best = distance;
                        bestSeat = seat.get();
                    }
                }
            }
            if (bestSeat == null) {
                return false;
            }
            rider.stopRiding();
            SeatBlock.sitDown(level, bestSeat, rider);
            return rider.isPassenger();
        } catch (ReflectiveOperationException | ClassCastException e) {
            return false;
        }
    }

    private static Object call(MethodHandle handle, Object argument) throws ReflectiveOperationException {
        try {
            return handle.invoke(argument);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new InvocationTargetException(e);
        }
    }
}
