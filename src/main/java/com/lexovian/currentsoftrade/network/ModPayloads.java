package com.lexovian.currentsoftrade.network;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.item.RouteJournalItem;
import com.lexovian.currentsoftrade.world.inventory.AnchorPointMenu;
import com.lexovian.currentsoftrade.world.inventory.RequestTradeMenu;
import com.lexovian.currentsoftrade.world.inventory.SendItemsMenu;
import com.lexovian.currentsoftrade.world.inventory.TravelMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;

public class ModPayloads {

    // --- Helper Methods ---

    private static final double MAX_HARBOR_INTERACT_DIST_SQ = 16.0 * 16.0;

    public static boolean isReachableHarbor(ServerPlayer player, BlockPos pos) {
        if (pos == null || pos.equals(BlockPos.ZERO)) return false;
        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > MAX_HARBOR_INTERACT_DIST_SQ) {
            return false;
        }
        Level level = player.level();
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof AnchorPointBlockEntity;
    }

    @org.jetbrains.annotations.Nullable
    public static BlockPos findAnchorPointNear(ServerPlayer player, BlockPos preferredPos) {
        if (isReachableHarbor(player, preferredPos)) {
            return preferredPos;
        }
        Level level = player.level();
        BlockPos playerPos = player.blockPosition();
        for (BlockPos check : BlockPos.betweenClosed(playerPos.offset(-5, -3, -5), playerPos.offset(5, 3, 5))) {
            if (level.isLoaded(check) && level.getBlockEntity(check) instanceof AnchorPointBlockEntity) {
                return check.immutable();
            }
        }
        return null;
    }

    @org.jetbrains.annotations.Nullable
    public static BlockPos resolveMenuHarbor(ServerPlayer player, BlockPos clientPos) {
        if (player.containerMenu instanceof AnchorPointMenu anchorMenu && isReachableHarbor(player, anchorMenu.getBlockPos())) {
            return anchorMenu.getBlockPos();
        }
        if (player.containerMenu instanceof TravelMenu travelMenu && isReachableHarbor(player, travelMenu.getCurrentPos())) {
            return travelMenu.getCurrentPos();
        }
        if (player.containerMenu instanceof SendItemsMenu sendItemsMenu && isReachableHarbor(player, sendItemsMenu.getCurrentPos())) {
            return sendItemsMenu.getCurrentPos();
        }
        if (player.containerMenu instanceof RequestTradeMenu requestMenu && isReachableHarbor(player, requestMenu.getCurrentPos())) {
            return requestMenu.getCurrentPos();
        }
        return findAnchorPointNear(player, clientPos);
    }

    // --- Open Travel GUI ---

    public record OpenTravelPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenTravelPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "open_travel"));
        public static final StreamCodec<ByteBuf, OpenTravelPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, OpenTravelPayload::pos, OpenTravelPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (com.lexovian.currentsoftrade.Config.ENABLE_ANCHOR_TRAVEL != null
                            && !com.lexovian.currentsoftrade.Config.ENABLE_ANCHOR_TRAVEL.get()) {
                        player.displayClientMessage(Component.translatable("message.currents_of_trade.travel_disabled_config"), true);
                        return;
                    }
                    BlockPos finalPos = resolveMenuHarbor(player, pos);
                    if (finalPos == null) return;
                    player.openMenu(new SimpleMenuProvider(
                            (id, inv, p) -> new TravelMenu(id, inv, ContainerLevelAccess.create(player.level(), finalPos), finalPos),
                            Component.translatable("gui.currents_of_trade.travel")
                    ));
                    player.inventoryMenu.broadcastChanges();
                }
            });
        }
    }

    // --- Execute Travel ---

    public record ExecuteTravelPayload(BlockPos pos, int shipClass) implements CustomPacketPayload {
        public static final Type<ExecuteTravelPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "execute_travel"));
        public static final StreamCodec<ByteBuf, ExecuteTravelPayload> STREAM_CODEC =
                StreamCodec.composite(
                        BlockPos.STREAM_CODEC, ExecuteTravelPayload::pos,
                        ByteBufCodecs.VAR_INT, ExecuteTravelPayload::shipClass,
                        ExecuteTravelPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof TravelMenu travelMenu) {
                        boolean success = travelMenu.executeTravel(player, shipClass);
                        if (success) {
                            player.closeContainer();
                        } else {
                            player.displayClientMessage(Component.translatable("message.currents_of_trade.travel_failed"), true);
                        }
                    }
                }
            });
        }
    }

    // --- Start Fast-Travel Voyage Departure (Space key while aboard waiting charter ship) ---

    public record StartVoyageDeparturePayload(int shipId) implements CustomPacketPayload {
        public static final Type<StartVoyageDeparturePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "start_voyage_departure"));
        public static final StreamCodec<ByteBuf, StartVoyageDeparturePayload> STREAM_CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, StartVoyageDeparturePayload::shipId, StartVoyageDeparturePayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.getVehicle() instanceof com.lexovian.currentsoftrade.entity.TradeBoatEntity boat
                            && boat.getId() == shipId
                            && boat.canPlayerStartDeparture(player)) {
                        boat.departNow();
                    }
                }
            });
        }
    }

    // --- Open Send Items GUI ---

    public record OpenSendItemsPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenSendItemsPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "open_send_items"));
        public static final StreamCodec<ByteBuf, OpenSendItemsPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, OpenSendItemsPayload::pos, OpenSendItemsPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos finalPos = resolveMenuHarbor(player, pos);
                    if (finalPos == null) return;
                    player.openMenu(new SimpleMenuProvider(
                            (id, inv, p) -> new SendItemsMenu(id, inv, ContainerLevelAccess.create(player.level(), finalPos), finalPos),
                            Component.translatable("gui.currents_of_trade.send_items.title")
                    ));
                    player.inventoryMenu.broadcastChanges();
                }
            });
        }
    }

    // --- Execute Send Cargo ---

    public record ExecuteSendCargoPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<ExecuteSendCargoPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "execute_send_cargo"));
        public static final StreamCodec<ByteBuf, ExecuteSendCargoPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, ExecuteSendCargoPayload::pos, ExecuteSendCargoPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof SendItemsMenu sendItemsMenu) {
                        boolean success = sendItemsMenu.executeSendCargo(player);
                        if (success) player.closeContainer();
                    }
                }
            });
        }
    }

    // --- Open Anchor Point GUI (Back button) ---

    public record OpenAnchorPointPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenAnchorPointPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "open_anchor_point"));
        public static final StreamCodec<ByteBuf, OpenAnchorPointPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, OpenAnchorPointPayload::pos, OpenAnchorPointPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos finalPos = resolveMenuHarbor(player, pos);
                    if (finalPos == null) return;

                    int harborLevel = 1;
                    if (player.level().getBlockEntity(finalPos) instanceof AnchorPointBlockEntity anchor) {
                        harborLevel = anchor.getTradeLevel();
                    }
                    final int finalLevel = harborLevel;
                    player.openMenu(new SimpleMenuProvider(
                            (id, inv, p) -> new AnchorPointMenu(id, inv, ContainerLevelAccess.create(player.level(), finalPos), finalPos),
                            Component.translatable("gui.currents_of_trade.anchor_point")
                    ), buf -> {
                        buf.writeBlockPos(finalPos);
                        buf.writeVarInt(finalLevel);
                    });
                    player.inventoryMenu.broadcastChanges();
                }
            });
        }
    }

    // --- Open Request Trade GUI ---

    public record OpenRequestTradePayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<OpenRequestTradePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "open_request_trade"));
        public static final StreamCodec<ByteBuf, OpenRequestTradePayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, OpenRequestTradePayload::pos, OpenRequestTradePayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos finalPos = resolveMenuHarbor(player, pos);
                    if (finalPos == null) return;
                    player.openMenu(new SimpleMenuProvider(
                            (id, inv, p) -> new RequestTradeMenu(id, inv, ContainerLevelAccess.create(player.level(), finalPos), finalPos),
                            Component.translatable("gui.currents_of_trade.request_trade.title")
                    ));
                    player.inventoryMenu.broadcastChanges();
                }
            });
        }
    }

    // --- Execute Request Trade (dispatch ship) ---

    public record ExecuteRequestTradePayload(BlockPos pos, int tradeIndex) implements CustomPacketPayload {
        public static final Type<ExecuteRequestTradePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "execute_request_trade"));
        public static final StreamCodec<ByteBuf, ExecuteRequestTradePayload> STREAM_CODEC =
                StreamCodec.composite(
                        BlockPos.STREAM_CODEC, ExecuteRequestTradePayload::pos,
                        ByteBufCodecs.VAR_INT,  ExecuteRequestTradePayload::tradeIndex,
                        ExecuteRequestTradePayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof RequestTradeMenu requestMenu) {
                        boolean success = requestMenu.executeRequestTrade(player, tradeIndex);
                        if (success) player.closeContainer();
                    }
                }
            });
        }
    }

    // --- Add Trade to Order ---

    public record AddTradeToOrderPayload(BlockPos pos, int tradeIndex, boolean maxAll) implements CustomPacketPayload {
        public static final Type<AddTradeToOrderPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "add_trade_to_order"));
        public static final StreamCodec<ByteBuf, AddTradeToOrderPayload> STREAM_CODEC =
                StreamCodec.composite(
                        BlockPos.STREAM_CODEC,  AddTradeToOrderPayload::pos,
                        ByteBufCodecs.VAR_INT,  AddTradeToOrderPayload::tradeIndex,
                        ByteBufCodecs.BOOL,     AddTradeToOrderPayload::maxAll,
                        AddTradeToOrderPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof RequestTradeMenu requestMenu) {
                        requestMenu.addCurrentTradeToOrder(player, tradeIndex, maxAll);
                    }
                }
            });
        }
    }

    // --- Sync Selected Trade Index ---

    public record SelectTradeIndexPayload(BlockPos pos, int tradeIndex) implements CustomPacketPayload {
        public static final Type<SelectTradeIndexPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "select_trade_index"));
        public static final StreamCodec<ByteBuf, SelectTradeIndexPayload> STREAM_CODEC =
                StreamCodec.composite(
                        BlockPos.STREAM_CODEC, SelectTradeIndexPayload::pos,
                        ByteBufCodecs.VAR_INT,  SelectTradeIndexPayload::tradeIndex,
                        SelectTradeIndexPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof RequestTradeMenu requestMenu) {
                        requestMenu.setSelectedTradeIndex(tradeIndex);
                    }
                }
            });
        }
    }

    // --- Reset Staged Order ---

    public record ResetTradeOrderPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<ResetTradeOrderPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "reset_trade_order"));
        public static final StreamCodec<ByteBuf, ResetTradeOrderPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, ResetTradeOrderPayload::pos, ResetTradeOrderPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof RequestTradeMenu requestMenu) {
                        requestMenu.resetStagedOrder(player);
                    }
                }
            });
        }
    }

    // --- Rename Harbor ---

    public record RenameHarborPayload(BlockPos pos, String newName) implements CustomPacketPayload {
        public static final Type<RenameHarborPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "rename_harbor"));
        public static final StreamCodec<ByteBuf, RenameHarborPayload> STREAM_CODEC =
                StreamCodec.composite(
                        BlockPos.STREAM_CODEC,       RenameHarborPayload::pos,
                        ByteBufCodecs.STRING_UTF8,   RenameHarborPayload::newName,
                        RenameHarborPayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos targetPos = resolveMenuHarbor(player, pos);
                    if (targetPos == null) return;
                    Level level = player.level();
                    if (level.getBlockEntity(targetPos) instanceof AnchorPointBlockEntity anchor) {
                        String trimmed = (newName != null) ? newName.trim() : "";
                        if (trimmed.isEmpty()) {
                            trimmed = AnchorPointBlockEntity.generateDynamicHarborName(level, targetPos);
                        }
                        if (trimmed.length() > 32) {
                            trimmed = trimmed.substring(0, 32);
                        }
                        anchor.setHarborName(trimmed);
                        player.displayClientMessage(
                                Component.translatable("message.currents_of_trade.harbor_renamed", trimmed), true);
                        level.playSound(null, targetPos,
                                SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, 1.0F, 1.0F);
                    }
                }
            });
        }
    }

    // --- Upgrade Harbor ---

    public record UpgradeHarborPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<UpgradeHarborPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "upgrade_harbor"));
        public static final StreamCodec<ByteBuf, UpgradeHarborPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, UpgradeHarborPayload::pos, UpgradeHarborPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos targetPos = resolveMenuHarbor(player, pos);
                    if (targetPos == null) return;
                    Level level = player.level();
                    if (level.getBlockEntity(targetPos) instanceof AnchorPointBlockEntity anchor) {
                        if (anchor.getTradeLevel() >= AnchorPointBlockEntity.MAX_HARBOR_LEVEL) {
                            player.displayClientMessage(
                                    Component.translatable("message.currents_of_trade.harbor_max_level"), true);
                            return;
                        }
                        if (!anchor.canUpgrade(player)) {
                            player.displayClientMessage(
                                    Component.translatable("message.currents_of_trade.harbor_cannot_afford"), true);
                            return;
                        }
                        anchor.executeUpgrade(player);
                        int newLevel = anchor.getTradeLevel();
                        String levelName = anchor.getHarborLevelName();
                        player.displayClientMessage(
                                Component.translatable("message.currents_of_trade.harbor_upgraded",
                                        newLevel, levelName), true);
                        level.playSound(null, targetPos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9F, 1.2F);
                        level.playSound(null, targetPos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.4F);
                        player.containerMenu.broadcastChanges();
                    }
                }
            });
        }
    }

    // --- Cycle Harbor Specialization (Lv.3+) ---

    public record CycleSpecializationPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<CycleSpecializationPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "cycle_specialization"));
        public static final StreamCodec<ByteBuf, CycleSpecializationPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, CycleSpecializationPayload::pos, CycleSpecializationPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos targetPos = resolveMenuHarbor(player, pos);
                    if (targetPos == null) return;
                    if (player.level().getBlockEntity(targetPos) instanceof AnchorPointBlockEntity anchor) {
                        anchor.tryCycleSpecialization(player);
                        if (player.containerMenu != null) {
                            player.containerMenu.broadcastChanges();
                        }
                    }
                }
            });
        }
    }

    // --- Repeat Last Trade Order Preset ---

    public record RepeatTradeOrderPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<RepeatTradeOrderPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "repeat_trade_order"));
        public static final StreamCodec<ByteBuf, RepeatTradeOrderPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, RepeatTradeOrderPayload::pos, RepeatTradeOrderPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    if (player.containerMenu instanceof RequestTradeMenu requestMenu) {
                        requestMenu.repeatLastTradeOrder(player);
                    }
                }
            });
        }
    }

    // --- Unload Ship Cargo to Nearby Harbor Depot ---

    private static boolean isUnloadablePlayerShip(@org.jetbrains.annotations.Nullable net.minecraft.world.entity.Entity e) {
        if (e == null || !e.isAlive()) return false;
        if (e instanceof com.lexovian.currentsoftrade.entity.SloopEntity sloop) {
            return !sloop.isCorsairShip() && !sloop.isMerchantShip();
        }
        if (e instanceof com.lexovian.currentsoftrade.entity.TradeBoatEntity tb) {
            return !tb.isOutboundTradeMission() && !tb.isWanderingTraderShip();
        }
        return false;
    }

    public record UnloadShipToHarborPayload(int entityId) implements CustomPacketPayload {
        public static final Type<UnloadShipToHarborPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "unload_ship_to_harbor"));
        public static final StreamCodec<ByteBuf, UnloadShipToHarborPayload> STREAM_CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, UnloadShipToHarborPayload::entityId, UnloadShipToHarborPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    Level level = player.level();
                    net.minecraft.world.Container shipContainer = null;
                    net.minecraft.world.entity.Entity shipEntity = null;

                    if (entityId >= 0) {
                        net.minecraft.world.entity.Entity e = level.getEntity(entityId);
                        if (isUnloadablePlayerShip(e) && player.distanceToSqr(e) <= 256.0) {
                            shipContainer = (net.minecraft.world.Container) e;
                            shipEntity = e;
                        }
                    }
                    if (shipContainer == null && player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu chestMenu) {
                        if (chestMenu.getContainer() instanceof net.minecraft.world.entity.Entity e
                                && isUnloadablePlayerShip(e) && player.distanceToSqr(e) <= 256.0) {
                            shipContainer = chestMenu.getContainer();
                            shipEntity = e;
                        }
                    }
                    if (shipContainer == null && isUnloadablePlayerShip(player.getVehicle())) {
                        shipContainer = (net.minecraft.world.Container) player.getVehicle();
                        shipEntity = player.getVehicle();
                    }
                    if (shipContainer == null || shipEntity == null) return;

                    BlockPos center = shipEntity.blockPosition();
                    BlockPos nearestAnchor = null;
                    double bestDistSq = Double.MAX_VALUE;
                    for (BlockPos check : BlockPos.betweenClosed(center.offset(-16, -6, -16), center.offset(16, 6, 16))) {
                        if (level.isLoaded(check) && level.getBlockEntity(check) instanceof AnchorPointBlockEntity) {
                            double dSq = check.distSqr(center);
                            if (dSq < bestDistSq) {
                                bestDistSq = dSq;
                                nearestAnchor = check.immutable();
                            }
                        }
                    }

                    if (nearestAnchor == null) {
                        player.displayClientMessage(Component.translatable("message.currents_of_trade.ship_unload_no_harbor"), true);
                        return;
                    }

                    String harborName = "Harbor";
                    if (level.getBlockEntity(nearestAnchor) instanceof AnchorPointBlockEntity anchor) {
                        harborName = anchor.getHarborName();
                    }

                    int transferred = com.lexovian.currentsoftrade.entity.TradeBoatEntity.unloadContainerToHarborStorage(
                            level, nearestAnchor, shipContainer);
                    if (transferred > 0) {
                        level.playSound(null, nearestAnchor, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 1.0F, 1.0F);
                        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                    nearestAnchor.getX() + 0.5, nearestAnchor.getY() + 1.2, nearestAnchor.getZ() + 0.5,
                                    10, 0.35, 0.25, 0.35, 0.05);
                        }
                        player.displayClientMessage(
                                Component.translatable("message.currents_of_trade.ship_unloaded_to_harbor", transferred, harborName),
                                true
                        );
                        player.containerMenu.broadcastChanges();
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.currents_of_trade.ship_unload_no_storage", harborName),
                                true
                        );
                    }
                }
            });
        }
    }

    // --- Select Route Journal Entry from Nautical Atlas GUI ---

    public record SelectJournalRoutePayload(boolean offhand, int routeIndex) implements CustomPacketPayload {
        public static final Type<SelectJournalRoutePayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "select_journal_route"));
        public static final StreamCodec<ByteBuf, SelectJournalRoutePayload> STREAM_CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.BOOL,    SelectJournalRoutePayload::offhand,
                        ByteBufCodecs.VAR_INT, SelectJournalRoutePayload::routeIndex,
                        SelectJournalRoutePayload::new
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    InteractionHand hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    ItemStack stack = player.getItemInHand(hand);
                    if (!(stack.getItem() instanceof RouteJournalItem)) {
                        stack = player.getMainHandItem();
                        if (!(stack.getItem() instanceof RouteJournalItem)) {
                            stack = player.getOffhandItem();
                        }
                        if (!(stack.getItem() instanceof RouteJournalItem)) {
                            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                                ItemStack invS = player.getInventory().getItem(i);
                                if (invS.getItem() instanceof RouteJournalItem) {
                                    stack = invS;
                                    break;
                                }
                            }
                        }
                    }
                    if (!(stack.getItem() instanceof RouteJournalItem)) return;
                    List<RouteJournalItem.RouteEntry> routes = RouteJournalItem.getRoutes(stack);
                    if (routeIndex < 0) {
                        int deleteIdx = -routeIndex - 1;
                        if (deleteIdx >= 0 && deleteIdx < routes.size()) {
                            RouteJournalItem.RouteEntry removed = routes.get(deleteIdx);
                            RouteJournalItem.removeRouteByIndex(stack, deleteIdx);
                            player.displayClientMessage(Component.translatable("message.currents_of_trade.journal_harbor_removed", removed.name()), true);
                            player.inventoryMenu.broadcastChanges();
                        }
                    } else if (routeIndex >= 0 && routeIndex < routes.size()) {
                        RouteJournalItem.setSelectedIndex(stack, routeIndex);
                        RouteJournalItem.RouteEntry selected = routes.get(routeIndex);
                        RouteJournalItem.syncActiveHarborTrades(stack, selected.pos(), player.serverLevel());
                        player.displayClientMessage(Component.translatable(
                                "message.currents_of_trade.journal_switched",
                                selected.name(),
                                selected.pos().getX(),
                                selected.pos().getZ(),
                                routeIndex + 1,
                                routes.size()
                        ), true);
                        player.inventoryMenu.broadcastChanges();
                    }
                }
            });
        }
    }

    // --- Deliver Daily Urgent Bounty directly at Anchor Point ---

    public record DeliverBountyPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<DeliverBountyPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "deliver_bounty"));
        public static final StreamCodec<ByteBuf, DeliverBountyPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, DeliverBountyPayload::pos, DeliverBountyPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos targetPos = resolveMenuHarbor(player, pos);
                    if (targetPos == null) return;
                    if (player.level().getBlockEntity(targetPos) instanceof AnchorPointBlockEntity anchor) {
                        anchor.tryDeliverUrgentBounty(player, null);
                    }
                }
            });
        }
    }

    // --- Toggle Lv.4+ Scheduled Auto-Dispatch Convoy ---

    public record ToggleAutoConvoyPayload(BlockPos pos) implements CustomPacketPayload {
        public static final Type<ToggleAutoConvoyPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "toggle_auto_convoy"));
        public static final StreamCodec<ByteBuf, ToggleAutoConvoyPayload> STREAM_CODEC =
                StreamCodec.composite(BlockPos.STREAM_CODEC, ToggleAutoConvoyPayload::pos, ToggleAutoConvoyPayload::new);

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    BlockPos targetPos = resolveMenuHarbor(player, pos);
                    if (targetPos == null) return;
                    if (player.level().getBlockEntity(targetPos) instanceof AnchorPointBlockEntity anchor) {
                        anchor.toggleAutoDispatch(player);
                    }
                }
            });
        }
    }

    // --- Port Exchange Payloads (C2S Actions & S2C Snapshot Sync) ---

    public record PortExchangeActionPayload(BlockPos exchangePos, int action, int paramA, int paramB) implements CustomPacketPayload {
        public static final Type<PortExchangeActionPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "port_exchange_action"));
        public static final StreamCodec<ByteBuf, PortExchangeActionPayload> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, PortExchangeActionPayload::exchangePos,
                ByteBufCodecs.VAR_INT, PortExchangeActionPayload::action,
                ByteBufCodecs.VAR_INT, PortExchangeActionPayload::paramA,
                ByteBufCodecs.VAR_INT, PortExchangeActionPayload::paramB,
                PortExchangeActionPayload::new
        );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (context.player() instanceof ServerPlayer player) {
                    com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu.handleAction(
                            player, exchangePos, action, paramA, paramB);
                }
            });
        }
    }

    public record PortExchangeSyncPayload(com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu.SyncSnapshot snapshot) implements CustomPacketPayload {
        public static final Type<PortExchangeSyncPayload> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "port_exchange_sync"));
        public static final StreamCodec<net.minecraft.network.FriendlyByteBuf, PortExchangeSyncPayload> STREAM_CODEC =
                StreamCodec.of(
                        (buf, payload) -> payload.snapshot().write(buf),
                        buf -> new PortExchangeSyncPayload(com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu.SyncSnapshot.read(buf))
                );

        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

        public void handle(IPayloadContext context) {
            context.enqueueWork(() -> {
                if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                    com.lexovian.currentsoftrade.client.ClientPayloadHandler.handlePortExchangeSync(snapshot);
                }
            });
        }
    }

    // --- Payload registration ---

    @EventBusSubscriber(modid = CurrentsofTrade.MODID)
    public static class ModPayloadHandler {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            PayloadRegistrar registrar = event.registrar("1.0.0");
            registrar.playToServer(OpenTravelPayload.TYPE,          OpenTravelPayload.STREAM_CODEC,          OpenTravelPayload::handle);
            registrar.playToServer(ExecuteTravelPayload.TYPE,       ExecuteTravelPayload.STREAM_CODEC,       ExecuteTravelPayload::handle);
            registrar.playToServer(StartVoyageDeparturePayload.TYPE, StartVoyageDeparturePayload.STREAM_CODEC, StartVoyageDeparturePayload::handle);
            registrar.playToServer(OpenSendItemsPayload.TYPE,       OpenSendItemsPayload.STREAM_CODEC,       OpenSendItemsPayload::handle);
            registrar.playToServer(ExecuteSendCargoPayload.TYPE,    ExecuteSendCargoPayload.STREAM_CODEC,    ExecuteSendCargoPayload::handle);
            registrar.playToServer(OpenAnchorPointPayload.TYPE,     OpenAnchorPointPayload.STREAM_CODEC,     OpenAnchorPointPayload::handle);
            registrar.playToServer(OpenRequestTradePayload.TYPE,    OpenRequestTradePayload.STREAM_CODEC,    OpenRequestTradePayload::handle);
            registrar.playToServer(ExecuteRequestTradePayload.TYPE, ExecuteRequestTradePayload.STREAM_CODEC, ExecuteRequestTradePayload::handle);
            registrar.playToServer(AddTradeToOrderPayload.TYPE,     AddTradeToOrderPayload.STREAM_CODEC,     AddTradeToOrderPayload::handle);
            registrar.playToServer(SelectTradeIndexPayload.TYPE,    SelectTradeIndexPayload.STREAM_CODEC,    SelectTradeIndexPayload::handle);
            registrar.playToServer(ResetTradeOrderPayload.TYPE,     ResetTradeOrderPayload.STREAM_CODEC,     ResetTradeOrderPayload::handle);
            registrar.playToServer(RenameHarborPayload.TYPE,        RenameHarborPayload.STREAM_CODEC,        RenameHarborPayload::handle);
            registrar.playToServer(UpgradeHarborPayload.TYPE,       UpgradeHarborPayload.STREAM_CODEC,       UpgradeHarborPayload::handle);
            registrar.playToServer(RepeatTradeOrderPayload.TYPE,    RepeatTradeOrderPayload.STREAM_CODEC,    RepeatTradeOrderPayload::handle);
            registrar.playToServer(UnloadShipToHarborPayload.TYPE,  UnloadShipToHarborPayload.STREAM_CODEC,  UnloadShipToHarborPayload::handle);
            registrar.playToServer(SelectJournalRoutePayload.TYPE,  SelectJournalRoutePayload.STREAM_CODEC,  SelectJournalRoutePayload::handle);
            registrar.playToServer(DeliverBountyPayload.TYPE,       DeliverBountyPayload.STREAM_CODEC,       DeliverBountyPayload::handle);
            registrar.playToServer(CycleSpecializationPayload.TYPE, CycleSpecializationPayload.STREAM_CODEC, CycleSpecializationPayload::handle);
            registrar.playToServer(ToggleAutoConvoyPayload.TYPE,    ToggleAutoConvoyPayload.STREAM_CODEC,    ToggleAutoConvoyPayload::handle);
            registrar.playToServer(PortExchangeActionPayload.TYPE,  PortExchangeActionPayload.STREAM_CODEC,  PortExchangeActionPayload::handle);
            registrar.playToClient(PortExchangeSyncPayload.TYPE,    PortExchangeSyncPayload.STREAM_CODEC,    PortExchangeSyncPayload::handle);
        }
    }
}
