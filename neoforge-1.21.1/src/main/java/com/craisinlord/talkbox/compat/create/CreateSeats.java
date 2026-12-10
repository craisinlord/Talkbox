package com.craisinlord.talkbox.compat.create;

import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CreateSeats implements AbilityHooks.Seats {
    private static final int BLOCK_SCAN = 8;

    @Override
    public boolean board(LivingEntity rider, Vec3 near, double radius) {
        Level level = rider.level();
        if (level.isClientSide()) {
            return false;
        }
        AbstractContraptionEntity bestEntity = null;
        int bestSeat = -1;
        double best = radius * radius;
        List<AbstractContraptionEntity> contraptions = level.getEntitiesOfClass(AbstractContraptionEntity.class, new AABB(near, near).inflate(radius + 32.0));
        for (AbstractContraptionEntity entity : contraptions) {
            Contraption contraption = entity.getContraption();
            if (contraption == null) {
                continue;
            }
            List<BlockPos> seats = contraption.getSeats();
            Collection<Integer> taken = contraption.getSeatMapping().values();
            for (int i = 0; i < seats.size(); i++) {
                if (taken.contains(i)) {
                    continue;
                }
                Vec3 global = entity.toGlobalVector(Vec3.atCenterOf(seats.get(i)), 1.0F);
                double distance = global.distanceToSqr(near);
                if (distance <= best) {
                    best = distance;
                    bestEntity = entity;
                    bestSeat = i;
                }
            }
        }
        if (bestEntity != null) {
            rider.stopRiding();
            bestEntity.addSittingPassenger(rider, bestSeat);
            return true;
        }
        Optional<BlockPos> seat = seatBlock(level, near, radius);
        if (seat.isEmpty()) {
            return false;
        }
        rider.stopRiding();
        SeatBlock.sitDown(level, seat.get(), rider);
        return rider.isPassenger();
    }

    public static Optional<BlockPos> seatBlock(Level level, Vec3 near, double radius) {
        int reach = (int) Math.min(BLOCK_SCAN, Math.ceil(radius));
        BlockPos center = BlockPos.containing(near);
        BlockPos found = null;
        double best = radius * radius;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-reach, -reach, -reach), center.offset(reach, reach, reach))) {
            if (!(level.getBlockState(pos).getBlock() instanceof SeatBlock) || SeatBlock.isSeatOccupied(level, pos)) {
                continue;
            }
            double distance = Vec3.atCenterOf(pos).distanceToSqr(near);
            if (distance <= best) {
                best = distance;
                found = pos.immutable();
            }
        }
        return Optional.ofNullable(found);
    }
}
