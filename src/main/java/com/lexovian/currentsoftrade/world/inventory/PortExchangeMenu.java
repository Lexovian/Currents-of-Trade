package com.lexovian.currentsoftrade.world.inventory;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.block.PortExchangeBlock;
import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.network.ModPayloads;
import com.lexovian.currentsoftrade.world.harbor.GuildReputationData;
import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import com.lexovian.currentsoftrade.world.market.HarborEconomyData;
import com.lexovian.currentsoftrade.world.market.MaritimeMarketEvent;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import com.lexovian.currentsoftrade.world.market.PortExchangeCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * Container menu for the 3-tab Port Exchange (Buy Exports, Sell Cargo, Harbor Treasury &amp; Insurance).
 */
public class PortExchangeMenu extends AbstractContainerMenu {

    public static final String MODE_CUSTOMS = "customs";

    public static final int ACTION_BUY = 0;
    public static final int ACTION_SELL = 1;
    public static final int ACTION_SELL_ALL = 2;
    public static final int ACTION_DEPOSIT = 3;
    public static final int ACTION_WITHDRAW = 4;
    public static final int ACTION_COLLECT_TARIFFS = 5;
    public static final int ACTION_BUY_INSURANCE = 6;

    public record SyncSnapshot(
            BlockPos exchangePos,
            BlockPos harborKey,
            int harborLevel,
            String mode,
            String regionId,
            String specId,
            String harborName,
            int treasury,
            int pendingTariffs,
            boolean insuranceActive,
            int insuranceHoursLeft,
            int[] demandDeltas,
            int[] remainingStock,
            int[] dailyBuyIds,
            int[] dailyWantedIds
    ) {
        public boolean isCustomsOnly() {
            return MODE_CUSTOMS.equals(mode);
        }

        public PortExchangeCatalog.StallCategory stallCategory() {
            return PortExchangeCatalog.StallCategory.byId(mode);
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(exchangePos);
            buf.writeBlockPos(harborKey);
            buf.writeVarInt(harborLevel);
            buf.writeUtf(mode, 32);
            buf.writeUtf(regionId, 32);
            buf.writeUtf(specId, 32);
            buf.writeUtf(harborName, 64);
            buf.writeVarInt(treasury);
            buf.writeVarInt(pendingTariffs);
            buf.writeBoolean(insuranceActive);
            buf.writeVarInt(insuranceHoursLeft);
            writeIntArr(buf, demandDeltas);
            writeIntArr(buf, remainingStock);
            writeIntArr(buf, dailyBuyIds);
            writeIntArr(buf, dailyWantedIds);
        }

        private static void writeIntArr(FriendlyByteBuf buf, int[] arr) {
            buf.writeVarInt(arr.length);
            for (int v : arr) buf.writeVarInt(v);
        }

        private static int[] readIntArr(FriendlyByteBuf buf) {
            int n = Math.min(256, buf.readVarInt());
            int[] out = new int[n];
            for (int i = 0; i < n; i++) out[i] = buf.readVarInt();
            return out;
        }

        public static SyncSnapshot read(FriendlyByteBuf buf) {
            BlockPos exPos = buf.readBlockPos();
            BlockPos hKey = buf.readBlockPos();
            int lvl = buf.readVarInt();
            String md = buf.readUtf(32);
            String reg = buf.readUtf(32);
            String sp = buf.readUtf(32);
            String name = buf.readUtf(64);
            int tr = buf.readVarInt();
            int pt = buf.readVarInt();
            boolean ins = buf.readBoolean();
            int insH = buf.readVarInt();
            return new SyncSnapshot(exPos, hKey, lvl, md, reg, sp, name, tr, pt, ins, insH,
                    readIntArr(buf), readIntArr(buf), readIntArr(buf), readIntArr(buf));
        }
    }

    private SyncSnapshot snapshot;
    private final Player player;

    public PortExchangeMenu(int containerId, Inventory inv, FriendlyByteBuf buf) {
        this(containerId, inv, SyncSnapshot.read(buf));
    }

    public PortExchangeMenu(int containerId, Inventory inv, SyncSnapshot snapshot) {
        super(CurrentsofTrade.PORT_EXCHANGE_MENU.get(), containerId);
        this.player = inv.player;
        this.snapshot = snapshot;
    }

    public SyncSnapshot getSnapshot() {
        return snapshot;
    }

    public void applySnapshot(SyncSnapshot updated) {
        this.snapshot = updated;
    }

    public MaritimeTradeRegion getRegion() {
        return MaritimeTradeRegion.byId(snapshot.regionId());
    }

    public HarborSpecialization getSpecialization() {
        return HarborSpecialization.byId(snapshot.specId());
    }

    public int getDemandDelta(int catalogIndex) {
        if (catalogIndex < 0 || catalogIndex >= snapshot.demandDeltas().length) return 0;
        return snapshot.demandDeltas()[catalogIndex];
    }

    public int getRemainingStock(int catalogIndex) {
        if (catalogIndex < 0 || catalogIndex >= snapshot.remainingStock().length) return 0;
        return snapshot.remainingStock()[catalogIndex];
    }

    public static SyncSnapshot buildSnapshot(
            ServerLevel sl,
            ServerPlayer player,
            BlockPos exchangePos,
            BlockPos harborKey,
            int harborLevel,
            MaritimeTradeRegion region,
            HarborSpecialization spec,
            String harborName,
            String mode,
            boolean validHarbor
    ) {
        HarborEconomyData econ = HarborEconomyData.get(sl);
        long currentDay = Math.floorDiv(sl.getOverworldClockTime(), 24000L);
        econ.syncMarketDay(harborKey, currentDay);
        if (validHarbor) {
            econ.syncDailyTariffs(harborKey, harborLevel, spec, currentDay);
        }

        List<PortExchangeCatalog.ExchangeEntry> all = PortExchangeCatalog.getAll();
        int[] deltas = new int[all.size()];
        int[] stocks = new int[all.size()];
        for (int i = 0; i < all.size(); i++) {
            deltas[i] = econ.getDemandPercentDelta(harborKey, all.get(i).item(), currentDay);
            stocks[i] = econ.getRemainingStock(harborKey, all.get(i).item(), harborLevel, spec, currentDay);
        }

        int[] buyIds = new int[0];
        int[] wantedIds = new int[0];
        if (!MODE_CUSTOMS.equals(mode)) {
            PortExchangeCatalog.StallCategory cat = PortExchangeCatalog.StallCategory.byId(mode);
            List<Integer> bList = PortExchangeCatalog.getDailyBuyIndices(exchangePos, cat, region, harborLevel, currentDay);
            List<Integer> wList = PortExchangeCatalog.getDailyWantedIndices(exchangePos, cat, region, currentDay);
            buyIds = bList.stream().mapToInt(Integer::intValue).toArray();
            wantedIds = wList.stream().mapToInt(Integer::intValue).toArray();
        }

        long nowTicks = sl.getGameTime();
        HarborEconomyData.InsurancePolicy pol = econ.getPolicy(player.getUUID(), nowTicks);
        boolean insActive = pol != null;
        int insHours = insActive ? Math.max(1, (int) Math.ceil((pol.expiresDayTime() - nowTicks) / 1000.0D)) : 0;

        return new SyncSnapshot(
                exchangePos,
                harborKey,
                harborLevel,
                mode,
                region.getId(),
                spec.getId(),
                harborName,
                econ.getTreasury(harborKey),
                econ.getPendingTariffs(harborKey),
                insActive,
                insHours,
                deltas,
                stocks,
                buyIds,
                wantedIds
        );
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        var st = player.level().getBlockState(snapshot.exchangePos());
        return player.distanceToSqr(
                snapshot.exchangePos().getX() + 0.5D,
                snapshot.exchangePos().getY() + 0.5D,
                snapshot.exchangePos().getZ() + 0.5D) <= 64.0D
                && (st.is(CurrentsofTrade.PORT_EXCHANGE.get()) || st.getBlock() instanceof com.lexovian.currentsoftrade.block.MarketStallBlock);
    }

    // --- Server-Side Trade & Economy Execution ---

    public static void handleAction(ServerPlayer player, BlockPos exchangePos, int action, int paramA, int paramB) {
        if (!(player.containerMenu instanceof PortExchangeMenu menu)) return;
        if (!menu.stillValid(player)) return;
        if (!(player.level() instanceof ServerLevel sl)) return;

        // Always use the server-validated container position (never trust client-sent coordinates)
        BlockPos targetPos = menu.getSnapshot().exchangePos();
        var block = sl.getBlockState(targetPos).getBlock();
        String mode = (block instanceof com.lexovian.currentsoftrade.block.MarketStallBlock ms)
                ? ms.getCategory().getId() : MODE_CUSTOMS;

        AnchorPointBlockEntity linked = PortExchangeBlock.findLinkedHarbor(sl, targetPos);
        boolean validHarbor = linked != null && linked.getHarborStatus() == AnchorPointBlockEntity.HarborStatus.VALID;
        BlockPos harborKey = linked != null ? linked.getBlockPos() : targetPos;
        int harborLevel = linked != null ? linked.getTradeLevel() : 1;
        MaritimeTradeRegion region = linked != null ? linked.getTradeRegion() : MaritimeTradeRegion.fromLevelAndPos(sl, targetPos);
        HarborSpecialization spec = linked != null ? linked.getSpecialization() : HarborSpecialization.NONE;
        String harborName = linked != null ? linked.getHarborName() : Component.translatable("block.currents_of_trade." + (MODE_CUSTOMS.equals(mode) ? "harbor_customs_house" : mode)).getString();

        HarborEconomyData econ = HarborEconomyData.get(sl);
        if (MODE_CUSTOMS.equals(mode) && linked != null) {
            econ.migrateStandaloneTreasury(targetPos, harborKey);
        }
        long currentDay = Math.floorDiv(sl.getOverworldClockTime(), 24000L);
        MaritimeMarketEvent activeEvent = MaritimeMarketEvent.getCurrent(sl);
        List<PortExchangeCatalog.ExchangeEntry> all = PortExchangeCatalog.getAll();

        switch (action) {
            case ACTION_BUY -> {
                if (MODE_CUSTOMS.equals(mode)) break;
                PortExchangeCatalog.StallCategory cat = PortExchangeCatalog.StallCategory.byId(mode);
                List<Integer> todayBuys = PortExchangeCatalog.getDailyBuyIndices(targetPos, cat, region, harborLevel, currentDay);
                if (!todayBuys.contains(paramA) || paramA < 0 || paramA >= all.size()) break;
                PortExchangeCatalog.ExchangeEntry entry = all.get(paramA);
                int availStock = econ.getRemainingStock(harborKey, entry.item(), harborLevel, spec, currentDay);
                if (!player.getAbilities().instabuild && availStock <= 0) break;
                int reqTimes = Math.max(1, Math.min(4, paramB));
                int times = player.getAbilities().instabuild ? reqTimes : Math.min(reqTimes, availStock);
                int unitCost = PortExchangeCatalog.getStallBuyPrice(entry, region);
                int totalCost = unitCost * times;
                if (!consumeDoubloons(player, econ, harborKey, totalCost)) break;
                if (!player.getAbilities().instabuild) {
                    econ.consumeStock(harborKey, entry.item(), times, currentDay);
                }

                int totalItems = entry.buyQty() * times;
                int maxStack = entry.item().getDefaultMaxStackSize();
                while (totalItems > 0) {
                    int give = Math.min(maxStack, totalItems);
                    ItemStack stack = new ItemStack(entry.item(), give);
                    PortExchangeCatalog.stampOrigin(stack, harborKey, region);
                    giveOrDrop(player, stack);
                    totalItems -= give;
                }
                sl.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.55F, 1.25F);
            }

            case ACTION_SELL -> {
                if (MODE_CUSTOMS.equals(mode)) break;
                if (paramA < 0 || paramA >= all.size()) break;
                PortExchangeCatalog.StallCategory cat = PortExchangeCatalog.StallCategory.byId(mode);
                PortExchangeCatalog.ExchangeEntry entry = all.get(paramA);
                if (entry.category() != cat) break;
                List<Integer> wanted = PortExchangeCatalog.getDailyWantedIndices(targetPos, cat, region, currentDay);
                int spotlightBonus = (!wanted.isEmpty() && wanted.get(0) == paramA) ? 15 : 0;
                boolean sellAllOfType = paramB > 1;
                int earned = sellMatchingInventory(sl, player, econ, harborKey, region, spec, activeEvent, entry, sellAllOfType, currentDay, spotlightBonus);
                if (earned > 0) {
                    payDoubloons(player, earned);
                    sl.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.4F);
                }
            }

            case ACTION_SELL_ALL -> {
                if (MODE_CUSTOMS.equals(mode)) break;
                PortExchangeCatalog.StallCategory cat = PortExchangeCatalog.StallCategory.byId(mode);
                List<Integer> wanted = PortExchangeCatalog.getDailyWantedIndices(targetPos, cat, region, currentDay);
                int spotlightIdx = wanted.isEmpty() ? -1 : wanted.get(0);
                int totalEarned = 0;
                for (int i = 0; i < all.size(); i++) {
                    PortExchangeCatalog.ExchangeEntry entry = all.get(i);
                    if (entry.category() != cat) continue;
                    int spotlightBonus = (i == spotlightIdx) ? 15 : 0;
                    totalEarned += sellMatchingInventory(sl, player, econ, harborKey, region, spec, activeEvent, entry, true, currentDay, spotlightBonus);
                }
                if (totalEarned > 0) {
                    payDoubloons(player, totalEarned);
                    sl.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.65F, 1.35F);
                }
            }

            case ACTION_DEPOSIT -> {
                if (!MODE_CUSTOMS.equals(mode)) break;
                int room = Math.max(0, 99999 - econ.getTreasury(harborKey));
                if (room <= 0) break;
                int req = Math.min(room, paramA <= 0 ? countInventoryDoubloons(player) : paramA);
                int taken = takeInventoryDoubloons(player, req);
                if (taken > 0) {
                    econ.depositTreasury(harborKey, taken);
                    sl.playSound(null, player.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 1.3F);
                }
            }

            case ACTION_WITHDRAW -> {
                if (!MODE_CUSTOMS.equals(mode)) break;
                int req = Math.max(1, Math.min(576, paramA));
                int withdrawn = econ.withdrawTreasury(harborKey, req);
                if (withdrawn > 0) {
                    payDoubloons(player, withdrawn);
                    sl.playSound(null, player.blockPosition(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 0.7F, 1.2F);
                }
            }

            case ACTION_COLLECT_TARIFFS -> {
                if (!MODE_CUSTOMS.equals(mode)) break;
                if (validHarbor) {
                    econ.syncDailyTariffs(harborKey, harborLevel, spec, currentDay);
                }
                int collected = econ.collectTariffsIntoTreasury(harborKey);
                if (collected > 0) {
                    sl.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.5F);
                }
            }

            case ACTION_BUY_INSURANCE -> {
                if (!MODE_CUSTOMS.equals(mode)) break;
                long nowTicks = sl.getGameTime();
                if (econ.hasActiveInsurance(player.getUUID(), nowTicks)) break;
                if (consumeDoubloons(player, econ, harborKey, HarborEconomyData.INSURANCE_COST_DBL)) {
                    econ.activateInsurance(player.getUUID(), harborKey, nowTicks);
                    sl.playSound(null, player.blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.PLAYERS, 0.8F, 1.15F);
                    if (sl.getServer() != null) {
                        var adv = sl.getServer().getAdvancements().get(
                                net.minecraft.resources.Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "insured_voyage"));
                        if (adv != null) {
                            for (String c : adv.value().criteria().keySet()) {
                                player.getAdvancements().award(adv, c);
                            }
                        }
                    }
                }
            }
        }

        // Push modified player inventory slots immediately to the client while the GUI is still open
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();

        SyncSnapshot updated = buildSnapshot(sl, player, targetPos, harborKey, harborLevel, region, spec, harborName, mode, validHarbor);
        menu.applySnapshot(updated);
        PacketDistributor.sendToPlayer(player, new ModPayloads.PortExchangeSyncPayload(updated));
    }

    private static int sellMatchingInventory(
            ServerLevel sl,
            ServerPlayer player,
            HarborEconomyData econ,
            BlockPos harborKey,
            MaritimeTradeRegion region,
            HarborSpecialization spec,
            MaritimeMarketEvent activeEvent,
            PortExchangeCatalog.ExchangeEntry entry,
            boolean allBatches,
            long currentDay,
            int spotlightBonusPct
    ) {
        Inventory inv = player.getInventory();
        // Collect matching slots sorted by non-same-origin & highest Long-Haul distance bonus first (also handles split stacks!)
        java.util.List<int[]> matchingSlots = new java.util.ArrayList<>();
        int totalOwned = 0;
        for (int slot = 0; slot < inv.getContainerSize(); slot++) {
            ItemStack st = inv.getItem(slot);
            if (!st.isEmpty() && st.getItem() == entry.item()) {
                int distPct = PortExchangeCatalog.computeDistanceBonusPercent(st, harborKey);
                int sameOrigin = PortExchangeCatalog.isSameOriginHarbor(st, harborKey) ? 1 : 0;
                matchingSlots.add(new int[]{slot, distPct, sameOrigin});
                totalOwned += st.getCount();
            }
        }
        int totalPossibleBatches = totalOwned / entry.sellQty();
        if (totalPossibleBatches <= 0) return 0;

        matchingSlots.sort((a, b) -> {
            int cmpOrigin = Integer.compare(a[2], b[2]); // non-same-origin first
            return cmpOrigin != 0 ? cmpOrigin : Integer.compare(b[1], a[1]);
        });
        int batchesToSell = allBatches ? totalPossibleBatches : 1;
        int totalEarned = 0;
        int repEligibleBatches = 0;

        for (int b = 0; b < batchesToSell; b++) {
            int remainingNeeded = entry.sellQty();
            int batchDistPct = 0;
            boolean anySameOrigin = false;
            for (int[] info : matchingSlots) {
                if (remainingNeeded <= 0) break;
                ItemStack st = inv.getItem(info[0]);
                if (st.isEmpty() || st.getItem() != entry.item()) continue;
                int take = Math.min(remainingNeeded, st.getCount());
                st.shrink(take);
                remainingNeeded -= take;
                batchDistPct = Math.max(batchDistPct, info[1]);
                if (info[2] != 0) anySameOrigin = true;
            }
            if (remainingNeeded == 0) {
                int demandDelta = econ.getDemandPercentDelta(harborKey, entry.item(), currentDay);
                int price = HarborEconomyData.computeBalancedSellPrice(region, spec, activeEvent, entry, demandDelta + spotlightBonusPct, batchDistPct);
                if (anySameOrigin) {
                    int localBuy = PortExchangeCatalog.getStallBuyPrice(entry, region);
                    int restockCap = localBuy >= 2 ? (localBuy - 1) : 1;
                    price = Math.min(price, Math.max(1, Math.min(restockCap, (int) Math.round(localBuy * 0.75D))));
                } else {
                    repEligibleBatches++;
                }
                totalEarned += price;
                econ.recordSale(harborKey, entry.item(), 1, currentDay);
            }
        }
        if (repEligibleBatches > 0) {
            GuildReputationData.awardReputation(sl, player, Math.min(20, repEligibleBatches * 2));
        }
        return totalEarned;
    }

    public static int countInventoryDoubloons(Player player) {
        int count = 0;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(CurrentsofTrade.DOUBLOON.get())) count += st.getCount();
        }
        return count;
    }

    private static int takeInventoryDoubloons(Player player, int needed) {
        int remaining = needed;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize() && remaining > 0; i++) {
            ItemStack st = inv.getItem(i);
            if (st.is(CurrentsofTrade.DOUBLOON.get())) {
                int take = Math.min(remaining, st.getCount());
                st.shrink(take);
                remaining -= take;
            }
        }
        return needed - remaining;
    }

    /** Pays from player inventory first, falling back to Harbor Treasury if needed. */
    private static boolean consumeDoubloons(Player player, HarborEconomyData econ, BlockPos harborKey, int cost) {
        if (player.getAbilities().instabuild) return true;
        int invAmt = countInventoryDoubloons(player);
        int trAmt = econ.getTreasury(harborKey);
        if (invAmt + trAmt < cost) return false;
        int fromInv = takeInventoryDoubloons(player, Math.min(cost, invAmt));
        int rem = cost - fromInv;
        if (rem > 0) {
            econ.withdrawTreasury(harborKey, rem);
        }
        return true;
    }

    private static void payDoubloons(ServerPlayer player, int amount) {
        int rem = amount;
        while (rem > 0) {
            int give = Math.min(64, rem);
            giveOrDrop(player, new ItemStack(CurrentsofTrade.DOUBLOON.get(), give));
            rem -= give;
        }
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
    }
}
