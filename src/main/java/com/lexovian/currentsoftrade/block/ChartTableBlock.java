package com.lexovian.currentsoftrade.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Captain's Chart Table — placeable navigation desk that opens the Nautical Atlas & Live Market Bulletin
 * directly from any harbor or cabin without needing to hold a Route Journal.
 */
public class ChartTableBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ChartTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                                  Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.isSecondaryUseActive()) {
            if (level.isClientSide) {
                level.playSound(player, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.85F, 1.05F);
                ClientOpener.open();
            } else if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                syncPlayerJournal(player, serverLevel);
            }
            return net.minecraft.world.ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) {
            level.playSound(player, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 0.85F, 1.05F);
            ClientOpener.open();
        } else if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            syncPlayerJournal(player, serverLevel);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void syncPlayerJournal(Player player, net.minecraft.server.level.ServerLevel serverLevel) {
        net.minecraft.world.item.ItemStack journal = net.minecraft.world.item.ItemStack.EMPTY;
        if (player.getMainHandItem().getItem() instanceof com.lexovian.currentsoftrade.item.RouteJournalItem) {
            journal = player.getMainHandItem();
        } else if (player.getOffhandItem().getItem() instanceof com.lexovian.currentsoftrade.item.RouteJournalItem) {
            journal = player.getOffhandItem();
        } else {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                net.minecraft.world.item.ItemStack s = player.getInventory().getItem(i);
                if (s.getItem() instanceof com.lexovian.currentsoftrade.item.RouteJournalItem) {
                    journal = s;
                    break;
                }
            }
        }
        if (journal.isEmpty()) return;
        java.util.List<String> pruned = com.lexovian.currentsoftrade.item.RouteJournalItem.pruneBrokenHarbors(journal, serverLevel);
        for (String name : pruned) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.currents_of_trade.journal_harbor_removed", name), false);
        }
        java.util.List<com.lexovian.currentsoftrade.item.RouteJournalItem.RouteEntry> routes =
                com.lexovian.currentsoftrade.item.RouteJournalItem.getRoutes(journal);
        if (!routes.isEmpty()) {
            int idx = Math.max(0, Math.min(routes.size() - 1, com.lexovian.currentsoftrade.item.RouteJournalItem.getSelectedIndex(journal)));
            com.lexovian.currentsoftrade.item.RouteJournalItem.syncActiveHarborTrades(journal, routes.get(idx).pos(), serverLevel);
        }
        player.inventoryMenu.broadcastChanges();
    }

    private static final class ClientOpener {
        static void open() {
            com.lexovian.currentsoftrade.client.gui.NauticalAtlasScreen.openFromTable();
        }
    }
}
