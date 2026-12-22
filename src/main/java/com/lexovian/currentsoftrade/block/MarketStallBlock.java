package com.lexovian.currentsoftrade.block;

import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu;
import com.lexovian.currentsoftrade.world.market.HarborEconomyData;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import com.lexovian.currentsoftrade.world.market.PortExchangeCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.network.NetworkHooks;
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
 * Specialized Maritime Market Stall block (Spice &amp; Provisions, Textile &amp; Luxury, or Relics &amp; Curios).
 * Links automatically to the nearest Harbor Anchor Point within 16 blocks and offers daily rotating
 * regional export &amp; import trade pools tailored to its stall category.
 */
public class MarketStallBlock extends HorizontalDirectionalBlock {

    private final PortExchangeCatalog.StallCategory category;

    public MarketStallBlock(PortExchangeCatalog.StallCategory category, Properties properties) {
        super(properties);
        this.category = category;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public PortExchangeCatalog.StallCategory getCategory() {
        return this.category;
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

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && level instanceof ServerLevel sl) {
            AnchorPointBlockEntity linked = PortExchangeBlock.findLinkedHarbor(sl, pos);
            boolean validHarbor = linked != null && linked.getHarborStatus() == AnchorPointBlockEntity.HarborStatus.VALID;
            BlockPos harborKey = linked != null ? linked.getBlockPos() : pos;
            int harborLevel = linked != null ? linked.getTradeLevel() : 1;
            MaritimeTradeRegion region = linked != null ? linked.getTradeRegion() : MaritimeTradeRegion.fromLevelAndPos(sl, pos);
            HarborSpecialization spec = linked != null ? linked.getSpecialization() : HarborSpecialization.NONE;
            String harborName = linked != null ? linked.getHarborName() : Component.translatable("block.currents_of_trade." + category.getId()).getString();

            PortExchangeMenu.SyncSnapshot snap = PortExchangeMenu.buildSnapshot(
                    sl, sp, pos, harborKey, harborLevel, region, spec, harborName, category.getId(), validHarbor);
            NetworkHooks.openScreen(sp,
                    new SimpleMenuProvider(
                            (containerId, inv, p) -> new PortExchangeMenu(containerId, inv, snap),
                            Component.translatable("block.currents_of_trade." + category.getId())
                    ),
                    buf -> snap.write(buf)
            );
        }
        return InteractionResult.CONSUME;
    }
}
