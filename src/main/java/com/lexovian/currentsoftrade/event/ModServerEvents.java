package com.lexovian.currentsoftrade.event;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.world.spawner.WanderingSailorSpawner;
import com.lexovian.currentsoftrade.world.village.VillagePoolInjection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.TickEvent;

@EventBusSubscriber(modid = CurrentsofTrade.MODID)
public class ModServerEvents {

    @SubscribeEvent
    public static void onPlayerLoggedIn(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)) return;
        if (!net.minecraftforge.fml.ModList.get().isLoaded("patchouli")) return;
        net.minecraft.nbt.CompoundTag pdata = player.getPersistentData();
        String flagKey = "currents_of_trade_almanac_given";
        if (pdata.getBoolean(flagKey)) return;
        try {
            Class<?> apiClass = Class.forName("vazkii.patchouli.api.PatchouliAPI");
            Object apiInstance = apiClass.getMethod("get").invoke(null);
            net.minecraft.resources.ResourceLocation bookId =
                    new net.minecraft.resources.ResourceLocation(CurrentsofTrade.MODID, "captains_almanac");
            Object result = apiInstance.getClass()
                    .getMethod("getBookStack", net.minecraft.resources.ResourceLocation.class)
                    .invoke(apiInstance, bookId);
            if (result instanceof net.minecraft.world.item.ItemStack bookStack && !bookStack.isEmpty()) {
                pdata.putBoolean(flagKey, true);
                if (!player.getInventory().add(bookStack)) {
                    player.drop(bookStack, false);
                }
            }
        } catch (Throwable t) {
            CurrentsofTrade.LOGGER.warn("Could not grant Patchouli Captain's Almanac: {}", t.toString());
        }
    }

    @SubscribeEvent
    public static void onItemCrafted(net.minecraftforge.event.entity.player.PlayerEvent.ItemCraftedEvent event) {
        if (event.getEntity().level() instanceof ServerLevel serverLevel) {
            com.lexovian.currentsoftrade.recipe.TreasureMapCraftingRecipe.resolvePendingTreasureMap(
                    event.getCrafting(), serverLevel, event.getEntity().blockPosition());
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            com.lexovian.currentsoftrade.recipe.TreasureMapCraftingRecipe.resolvePendingTreasureMap(
                    event.getItemStack(), serverLevel, event.getEntity().blockPosition());
        }
        if (SloopEntity.tryCustomizeNearbyShip(event.getEntity(), event.getHand())) {
            event.getEntity().swing(event.getHand(), true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onNeighborNotify(net.minecraftforge.event.level.BlockEvent.NeighborNotifyEvent event) {
        // Any block change (place, break, bucket, fluid spread, piston) invalidates the ship nav cache of that chunk
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            com.lexovian.currentsoftrade.entity.TradeBoatEntity.invalidateChunkNavAt(serverLevel, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (com.lexovian.currentsoftrade.item.AnimalCageItem.tryCaptureEntity(event.getEntity(), event.getTarget(), event.getHand())) {
            event.getEntity().swing(event.getHand(), true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        com.lexovian.currentsoftrade.world.village.CoastalWaterCheckProcessor.clearCache();
        com.lexovian.currentsoftrade.block.entity.LighthouseBlockEntity.clearCache();
        VillagePoolInjection.inject(event.getServer());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.level instanceof ServerLevel serverLevel) {
            WanderingSailorSpawner.serverTick(serverLevel);
            com.lexovian.currentsoftrade.entity.DriftingFlotsamEntity.tickOceanFlotsamSpawner(serverLevel);
            com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.serverTick(serverLevel);
        }
    }

    @SubscribeEvent
    public static void onRegisterCommands(net.minecraftforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(
                net.minecraft.commands.Commands.literal("cot")
                        .then(net.minecraft.commands.Commands.literal("rank").executes(ctx -> {
                            net.minecraft.server.level.ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (player.level() instanceof ServerLevel sl) {
                                var data = com.lexovian.currentsoftrade.world.harbor.GuildReputationData.get(sl);
                                int pts = data.getReputation(player.getUUID());
                                var rank = data.getRank(player.getUUID());
                                int discPct = (int) Math.round(rank.feeDiscount * 100.0D);
                                ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable(
                                        "message.currents_of_trade.cot_rank_info", rank.getDisplayName(), pts, discPct), false);
                            }
                            return 1;
                        })
                        .then(net.minecraft.commands.Commands.literal("add")
                                .requires(src -> src.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp && sp.getAbilities().instabuild)
                                .then(net.minecraft.commands.Commands.argument("points", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1000))
                                        .executes(ctx -> {
                                            net.minecraft.server.level.ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            if (player.getAbilities().instabuild && player.level() instanceof ServerLevel sl) {
                                                int amt = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "points");
                                                com.lexovian.currentsoftrade.world.harbor.GuildReputationData.awardReputation(sl, player, amt);
                                                var data = com.lexovian.currentsoftrade.world.harbor.GuildReputationData.get(sl);
                                                int pts = data.getReputation(player.getUUID());
                                                var rank = data.getRank(player.getUUID());
                                                int discPct = (int) Math.round(rank.feeDiscount * 100.0D);
                                                ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable(
                                                        "message.currents_of_trade.cot_rank_info", rank.getDisplayName(), pts, discPct), false);
                                            }
                                            return 1;
                                        }))))
                        .then(net.minecraft.commands.Commands.literal("wind").executes(ctx -> {
                            net.minecraft.server.level.ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (player.level() instanceof ServerLevel sl) {
                                String windName = com.lexovian.currentsoftrade.world.market.TradeWinds.getWindCardinal(sl);
                                ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable(
                                        "message.currents_of_trade.cot_wind_info", windName), false);
                            }
                            return 1;
                        }))
                        .then(net.minecraft.commands.Commands.literal("market").executes(ctx -> {
                            net.minecraft.server.level.ServerPlayer player = ctx.getSource().getPlayerOrException();
                            if (player.level() instanceof ServerLevel sl) {
                                var evt = com.lexovian.currentsoftrade.world.market.MaritimeMarketEvent.getCurrent(sl);
                                int daysLeft = com.lexovian.currentsoftrade.world.market.MaritimeMarketEvent.getDaysRemaining(sl);
                                ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable(
                                        "message.currents_of_trade.cot_market_info",
                                        evt.getDisplayName(), evt.getDescription(), daysLeft), false);
                            }
                            return 1;
                        }))
                        .then(net.minecraft.commands.Commands.literal("corsair")
                                .requires(src -> src.hasPermission(2))
                                .then(net.minecraft.commands.Commands.literal("sloop").executes(ctx ->
                                        spawnCorsairCommand(ctx.getSource(), com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.CorsairTier.SLOOP)))
                                .then(net.minecraft.commands.Commands.literal("brig").executes(ctx ->
                                        spawnCorsairCommand(ctx.getSource(), com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.CorsairTier.BRIG)))
                                .then(net.minecraft.commands.Commands.literal("galleon").executes(ctx ->
                                        spawnCorsairCommand(ctx.getSource(), com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.CorsairTier.GALLEON))))
        );
    }

    private static int spawnCorsairCommand(net.minecraft.commands.CommandSourceStack src,
                                           com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.CorsairTier tier)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer player = src.getPlayerOrException();
        if (!(player.level() instanceof ServerLevel sl)) return 0;

        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        double baseAngle = Math.atan2(look.z, look.x);
        double[] dists = { 28.0D, 36.0D, 20.0D, 44.0D };
        double[] angleOffsets = { 0.0D, 0.45D, -0.45D, 1.0D, -1.0D, Math.PI };

        for (double dist : dists) {
            for (double aOff : angleOffsets) {
                int x = (int) Math.floor(player.getX() + Math.cos(baseAngle + aOff) * dist);
                int z = (int) Math.floor(player.getZ() + Math.sin(baseAngle + aOff) * dist);
                int surfaceY = sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, surfaceY, z);
                net.minecraft.core.BlockPos waterPos = pos.below();
                if (sl.getBlockState(pos).isAir()
                        && sl.getFluidState(waterPos).is(net.minecraft.tags.FluidTags.WATER)
                        && sl.getFluidState(waterPos.below()).is(net.minecraft.tags.FluidTags.WATER)) {
                    float yaw = (float) (Math.atan2(player.getZ() - z, player.getX() - x) * (180.0D / Math.PI)) - 90.0F;
                    var ship = com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.spawnCorsairShip(sl, waterPos, yaw, tier, player);
                    if (ship != null) {
                        src.sendSuccess(() -> net.minecraft.network.chat.Component.translatable(
                                "message.currents_of_trade.cot_corsair_spawned", ship.getDisplayName()), false);
                        return 1;
                    }
                }
            }
        }
        src.sendFailure(net.minecraft.network.chat.Component.translatable("message.currents_of_trade.cot_corsair_no_water"));
        return 0;
    }
}
