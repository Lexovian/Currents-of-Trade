package com.lexovian.currentsoftrade.block;

import com.lexovian.currentsoftrade.entity.CargoBoatEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Heavy cast-iron & oak Mooring Bollard for piers and docks.
 * Right-click to tether or release the nearest Sloop or Cargo Ship within 12 blocks so it stays moored cleanly at the dock.
 */
public class MooringBollardBlock extends Block {

    public static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 13.0, 13.0);

    public MooringBollardBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                                  Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                toggleMooring(serverLevel, pos, player);
            }
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            toggleMooring(serverLevel, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void toggleMooring(ServerLevel level, BlockPos pos, Player player) {
        AABB search = new AABB(pos).inflate(12.0D);

        // 1. Check if any ship is already moored to THIS bollard -> unmoor it
        List<SloopEntity> sloops = level.getEntitiesOfClass(SloopEntity.class, search,
                s -> s.isAlive() && !s.isMerchantShip() && !s.isCorsairShip());
        for (SloopEntity s : sloops) {
            if (pos.equals(s.getMooredPos())) {
                s.setMooredPos(null);
                level.playSound(null, pos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 6, 0.2, 0.15, 0.2, 0.02);
                if (player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.currents_of_trade.bollard_unmoored"), true);
                }
                return;
            }
        }
        List<TradeBoatEntity> tradeBoats = level.getEntitiesOfClass(TradeBoatEntity.class, search,
                t -> t.isAlive() && (t.isPlayerControlled() || t.isPlayerPlacedIdle()));
        for (TradeBoatEntity t : tradeBoats) {
            if (pos.equals(t.getMooredPos())) {
                t.setMooredPos(null);
                level.playSound(null, pos, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 6, 0.2, 0.15, 0.2, 0.02);
                if (player instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.currents_of_trade.bollard_unmoored"), true);
                }
                return;
            }
        }

        // 2. Otherwise moor the nearest eligible ship within 12 blocks
        SloopEntity nearestSloop = null;
        double bestDist = Double.MAX_VALUE;
        for (SloopEntity s : sloops) {
            double d = s.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d < bestDist) {
                bestDist = d;
                nearestSloop = s;
            }
        }
        TradeBoatEntity nearestTrade = null;
        double bestTradeDist = Double.MAX_VALUE;
        for (TradeBoatEntity t : tradeBoats) {
            double d = t.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d < bestTradeDist) {
                bestTradeDist = d;
                nearestTrade = t;
            }
        }

        if (nearestSloop != null && bestDist <= bestTradeDist) {
            nearestSloop.setMooredPos(pos.immutable());
            level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1.0F, 1.05F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 6, 0.25, 0.15, 0.25, 0.02);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.currents_of_trade.bollard_moored"), true);
            }
            return;
        }
        if (nearestTrade != null) {
            nearestTrade.setMooredPos(pos.immutable());
            level.playSound(null, pos, SoundEvents.LEASH_KNOT_PLACE, SoundSource.BLOCKS, 1.0F, 1.05F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5, 6, 0.25, 0.15, 0.25, 0.02);
            if (player instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable("message.currents_of_trade.bollard_moored"), true);
            }
            return;
        }

        if (player instanceof ServerPlayer sp) {
            sp.displayClientMessage(Component.translatable("message.currents_of_trade.bollard_no_ship"), true);
        }
    }
}
