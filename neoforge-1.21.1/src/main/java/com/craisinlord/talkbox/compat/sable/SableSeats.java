package com.craisinlord.talkbox.compat.sable;

import com.craisinlord.talkbox.compat.create.CreateSeats;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

final class SableSeats implements AbilityHooks.Seats {
    @Override
    public boolean board(LivingEntity rider, Vec3 near, double radius) {
        if (!(rider.level() instanceof ServerLevel level)) {
            return false;
        }
        BlockPos bestSeat = null;
        double best = radius * radius;
        for (ServerSubLevel ship : ShipIndex.ships(level)) {
            Vec3 local = ship.logicalPose().transformPositionInverse(near);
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
    }
}
