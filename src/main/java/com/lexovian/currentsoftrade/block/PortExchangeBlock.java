package com.lexovian.currentsoftrade.block;

import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu;
import com.lexovian.currentsoftrade.world.market.HarborEconomyData;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Maritime Port Exchange counter block.
 * Links automatically to the nearest Anchor Point within 16 blocks (sharing its Harbor Level,
 * climate region, specialization, treasury, and dynamic Supply/Demand state). If placed standalone,
 * operates as a Level 1 local market for its biome's trade region.
 */
public class PortExchangeBlock extends HorizontalDirectionalBlock {

    public static final MapCodec<PortExchangeBlock> CODEC = simpleCodec(PortExchangeBlock::new);

    public PortExchangeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Nullable
    public static AnchorPointBlockEntity findLinkedHarbor(Level level, BlockPos exchangePos) {
        AnchorPointBlockEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(exchangePos.offset(-16, -6, -16), exchangePos.offset(16, 6, 16))) {
            if (level.getBlockEntity(p) instanceof AnchorPointBlockEntity anchor) {
                double d = p.distSqr(exchangePos);
                if (d < bestDist) {
                    bestDist = d;
                    best = anchor;
                }
            }
        }
        return best;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide && level instanceof ServerLevel sl) {
            // Drop any Doubloons stored in a standalone Customs House treasury so coins are never stranded!
            int stranded = HarborEconomyData.get(sl).drainTreasury(pos);
            while (stranded > 0) {
                int drop = Math.min(64, stranded);
                net.minecraft.world.Containers.dropItemStack(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        new net.minecraft.world.item.ItemStack(com.lexovian.currentsoftrade.CurrentsofTrade.DOUBLOON.get(), drop));
                stranded -= drop;
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            AnchorPointBlockEntity linked = findLinkedHarbor(sl, pos);
            boolean validHarbor = linked != null && linked.getHarborStatus() == AnchorPointBlockEntity.HarborStatus.VALID;
            BlockPos harborKey = linked != null ? linked.getBlockPos() : pos;
            if (linked != null) {
                HarborEconomyData.get(sl).migrateStandaloneTreasury(pos, harborKey);
            }
            int harborLevel = linked != null ? linked.getTradeLevel() : 1;
            MaritimeTradeRegion region = linked != null ? linked.getTradeRegion() : MaritimeTradeRegion.fromLevelAndPos(sl, pos);
            HarborSpecialization spec = linked != null ? linked.getSpecialization() : HarborSpecialization.NONE;
            String harborName = linked != null ? linked.getHarborName() : Component.translatable("block.currents_of_trade.harbor_customs_house").getString();

            PortExchangeMenu.SyncSnapshot snap = PortExchangeMenu.buildSnapshot(
                    sl, sp, pos, harborKey, harborLevel, region, spec, harborName, PortExchangeMenu.MODE_CUSTOMS, validHarbor);
            sp.openMenu(
                    new SimpleMenuProvider(
                            (containerId, inv, p) -> new PortExchangeMenu(containerId, inv, snap),
                            Component.translatable("gui.currents_of_trade.port_exchange")
                    ),
                    buf -> snap.write(buf)
            );
        }
        return InteractionResult.CONSUME;
    }
}
