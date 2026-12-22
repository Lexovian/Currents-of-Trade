package com.lexovian.currentsoftrade.block;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.world.inventory.AnchorPointMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class AnchorPointBlock extends Block implements EntityBlock {

    public static final BooleanProperty TRIGGERED = BlockStateProperties.TRIGGERED;

    public AnchorPointBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(TRIGGERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TRIGGERED);
    }

    // --- Block Entity Lifecycle ---

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AnchorPointBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> blockEntityType) {
        if (level.isClientSide) return null;
        return blockEntityType == CurrentsofTrade.ANCHOR_POINT_BE.get()
                ? (lvl, pos, st, be) -> AnchorPointBlockEntity.serverTick(lvl, pos, st, (AnchorPointBlockEntity) be)
                : null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
                String harborName = "Harbor";
                if (level.getBlockEntity(pos) instanceof AnchorPointBlockEntity anchor) {
                    harborName = anchor.getHarborName();
                } else {
                    String savedName = com.lexovian.currentsoftrade.world.harbor.HarborSavedData.get(serverLevel).getHarborName(pos);
                    if (savedName != null) harborName = savedName;
                }
                com.lexovian.currentsoftrade.world.harbor.HarborSavedData.get(serverLevel).removeHarbor(pos);
                // Refund any Doubloons stored in this Harbor's Customs Treasury so moving/breaking the Anchor Point never strands coins!
                int treasuryCoins = com.lexovian.currentsoftrade.world.market.HarborEconomyData.get(serverLevel).drainTreasury(pos);
                while (treasuryCoins > 0) {
                    int drop = Math.min(64, treasuryCoins);
                    net.minecraft.world.Containers.dropItemStack(serverLevel, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            new ItemStack(CurrentsofTrade.DOUBLOON.get(), drop));
                    treasuryCoins -= drop;
                }

                if (serverLevel.getServer() != null) {
                    for (ServerPlayer player : serverLevel.getServer().getPlayerList().getPlayers()) {
                        boolean removedAny = false;
                        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                            ItemStack item = player.getInventory().getItem(i);
                            if (item.getItem() instanceof com.lexovian.currentsoftrade.item.RouteJournalItem) {
                                if (com.lexovian.currentsoftrade.item.RouteJournalItem.removeRoute(item, pos)) {
                                    removedAny = true;
                                }
                            }
                        }
                        if (removedAny) {
                            player.displayClientMessage(
                                    Component.translatable("message.currents_of_trade.journal_harbor_removed", harborName),
                                    false
                            );
                        }
                    }
                }
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    // --- Redstone Automation & Comparator Output ---

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide) return;

        boolean hasSignal = level.hasNeighborSignal(pos) || level.hasNeighborSignal(pos.above());
        boolean wasTriggered = state.getValue(TRIGGERED);

        if (hasSignal && !wasTriggered) {
            level.setBlock(pos, state.setValue(TRIGGERED, true), 4);
            if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof AnchorPointBlockEntity anchor) {
                anchor.tryRedstoneAutoDispatch(serverLevel);
            }
        } else if (!hasSignal && wasTriggered) {
            level.setBlock(pos, state.setValue(TRIGGERED, false), 4);
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AnchorPointBlockEntity anchor) {
            return anchor.getComparatorSignal();
        }
        return 0;
    }

    // --- Placement & Setup ---

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof AnchorPointBlockEntity anchor && anchor.hasPersistentUpgradeState()) {
            ItemStack drop = new ItemStack(this.asItem());
            net.minecraft.nbt.CompoundTag savedHarbor = anchor.saveToItemTag(level.registryAccess());
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, drop,
                    tag -> tag.put("SavedHarborData", savedHarbor));
            net.minecraft.world.entity.item.ItemEntity itemEntity = new net.minecraft.world.entity.item.ItemEntity(
                    level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, drop);
            itemEntity.setDefaultPickUpDelay();
            level.addFreshEntity(itemEntity);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder params) {
        java.util.List<ItemStack> drops = super.getDrops(state, params);
        BlockEntity be = params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (be instanceof AnchorPointBlockEntity anchor && anchor.hasPersistentUpgradeState()) {
            net.minecraft.nbt.CompoundTag savedHarbor = anchor.saveToItemTag(params.getLevel().registryAccess());
            for (ItemStack drop : drops) {
                if (drop.is(this.asItem())) {
                    net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, drop,
                            tag -> tag.put("SavedHarborData", savedHarbor));
                    break;
                }
            }
        }
        return drops;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof AnchorPointBlockEntity anchor) {
                anchor.setOwnerUUID(player.getUUID());
                boolean restoredFromItem = false;
                try {
                    net.minecraft.world.item.component.CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
                    if (customData != null) {
                        net.minecraft.nbt.CompoundTag rootTag = customData.copyTag();
                        if (rootTag.contains("SavedHarborData", net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                            anchor.loadFromItemTag(rootTag.getCompound("SavedHarborData"), level.registryAccess());
                            restoredFromItem = true;
                        }
                    }
                    if (stack.has(DataComponents.CUSTOM_NAME)) {
                        anchor.setHarborName(stack.getHoverName().getString());
                    } else if (!restoredFromItem || anchor.getHarborName().trim().isEmpty()) {
                        anchor.initDefaultHarborName(AnchorPointBlockEntity.generateDynamicHarborName(level, pos));
                    }
                } catch (Throwable t) {
                    CurrentsofTrade.LOGGER.error("Failed to initialize harbor name for anchor point at {}", pos, t);
                }
                anchor.seedRegionalTradesIfEmpty();
                level.sendBlockUpdated(pos, state, state, 3);

                AnchorPointBlockEntity.HarborStatus status = anchor.getHarborStatus();
                if (status != AnchorPointBlockEntity.HarborStatus.VALID) {
                    Component warnMsg = switch (status) {
                        case TOO_SMALL -> Component.translatable("message.currents_of_trade.harbor_too_small");
                        case UNDERGROUND -> Component.translatable("message.currents_of_trade.harbor_underground");
                        case TOO_SHALLOW -> Component.translatable("message.currents_of_trade.harbor_too_shallow");
                        case WRONG_DIMENSION -> Component.translatable("message.currents_of_trade.overworld_only");
                        default -> Component.translatable("message.currents_of_trade.anchor_placed_no_water");
                    };
                    player.displayClientMessage(warnMsg, true);
                } else {
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.harbor_established", anchor.getHarborName()), true);
                }
            }
        }
    }

    // --- Interaction ---

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.is(Items.NAME_TAG) && stack.has(DataComponents.CUSTOM_NAME)) {
            if (!level.isClientSide) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof AnchorPointBlockEntity anchor) {
                    String newName = stack.getHoverName().getString();
                    anchor.setHarborName(newName);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8F, 1.2F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.harbor_renamed", newName), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!stack.isEmpty()
                && (stack.getItem() instanceof com.lexovian.currentsoftrade.item.NauticalChartItem
                || stack.getItem() instanceof com.lexovian.currentsoftrade.item.RouteJournalItem
                || stack.getItem() instanceof com.lexovian.currentsoftrade.item.TradeLedgerItem)) {
            InteractionResult res = stack.useOn(new net.minecraft.world.item.context.UseOnContext(level, player, hand, stack, hitResult));
            return res.consumesAction() ? ItemInteractionResult.sidedSuccess(level.isClientSide) : ItemInteractionResult.FAIL;
        }
        if (!stack.isEmpty()) {
            if (level.getBlockEntity(pos) instanceof AnchorPointBlockEntity anchor) {
                if (anchor.tryDeliverUrgentBounty(player, stack)) {
                    return ItemInteractionResult.sidedSuccess(level.isClientSide);
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hitResult);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            int harborLevel = 1;
            if (level.getBlockEntity(pos) instanceof AnchorPointBlockEntity anchor) {
                harborLevel = anchor.getTradeLevel();
            }
            final int finalLevel = harborLevel;
            serverPlayer.openMenu(new SimpleMenuProvider(
                    (containerId, playerInventory, p) -> new AnchorPointMenu(containerId, playerInventory, ContainerLevelAccess.create(level, pos), pos),
                    Component.translatable("gui.currents_of_trade.anchor_point")
            ), buf -> {
                buf.writeBlockPos(pos);
                buf.writeVarInt(finalLevel);
            });
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    // --- Visual & Ambient Effects ---

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!level.isClientSide) return;
        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof AnchorPointBlockEntity anchor)) return;

        int lvl = anchor.getTradeLevel();
        if (lvl <= 1) return;

        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.8;
        double y = pos.getY() + 1.0 + random.nextDouble() * 0.2;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.8;

        if (lvl == 2 && random.nextFloat() < 0.25F) {
            level.addParticle(ParticleTypes.SPLASH, x, y, z, 0.0, 0.04, 0.0);
        } else if (lvl == 3 && random.nextFloat() < 0.35F) {
            level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0.0, 0.03, 0.0);
        } else if (lvl == 4 && random.nextFloat() < 0.40F) {
            if (random.nextBoolean()) {
                level.addParticle(ParticleTypes.BUBBLE_POP, x, y, z, 0.0, 0.03, 0.0);
            } else {
                level.addParticle(ParticleTypes.GLOW, x, y + 0.1, z, 0.0, 0.02, 0.0);
            }
        } else if (lvl >= 5 && random.nextFloat() < 0.50F) {
            float r = random.nextFloat();
            if (r < 0.4F) {
                level.addParticle(ParticleTypes.WAX_ON, x, y + 0.15, z, 0.0, 0.03, 0.0);
            } else if (r < 0.75F) {
                level.addParticle(ParticleTypes.GLOW, x, y + 0.1, z, 0.0, 0.02, 0.0);
            } else {
                level.addParticle(ParticleTypes.GLOW_SQUID_INK, x, y + 0.1, z, 0.0, 0.01, 0.0);
            }
        }
    }
}
