package com.lexovian.currentsoftrade.world.market;

import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * World-persisted dynamic maritime economy state:
 * <ul>
 *   <li><b>Per-Harbor Supply &amp; Demand:</b> Flooding one port lowers prices down to -40%, while unserved goods rise up to +35% shortage premium.</li>
 *   <li><b>Harbor Treasury &amp; Daily Port Tariffs:</b> Each harbor holds a Doubloon treasury and accrues passive daily customs revenue based on level and specialization.</li>
 *   <li><b>Voyage Cargo Insurance:</b> Players can insure their ship for 2 Minecraft days (12 Dbl); if sunk by Corsairs, 60% of cargo value (min 24 Dbl, max 120 Dbl) is refunded to their home harbor treasury.</li>
 * </ul>
 */
public class HarborEconomyData extends SavedData {

    private static final String DATA_NAME = "currents_of_trade_harbor_economy";

    public static final int INSURANCE_COST_DBL = 12;
    public static final long INSURANCE_DURATION_TICKS = 48000L; // 2 Minecraft days
    public static final int INSURANCE_MIN_PAYOUT = 24;
    public static final int INSURANCE_MAX_PAYOUT = 120;

    public static final class HarborAccount {
        public int treasury = 0;
        public int pendingTariffs = 0;
        public long lastTariffDay = -1L;
        public long lastDecayDay = -1L;
        public long lastStockDay = -1L;
        /** Positive = oversupplied (price drops, max +6 => -30%); Negative = scarce (price rises, min -5 => +25%). */
        public final Map<String, Integer> pressure = new HashMap<>();
        /** Batches bought by players today per item (resets each Minecraft day). */
        public final Map<String, Integer> dailyBought = new HashMap<>();
    }

    public record InsurancePolicy(BlockPos homeHarbor, long expiresDayTime) {}

    private final Map<Long, HarborAccount> harbors = new HashMap<>();
    private final Map<UUID, InsurancePolicy> policies = new HashMap<>();

    public static HarborEconomyData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(HarborEconomyData::new, HarborEconomyData::load),
                DATA_NAME
        );
    }

    public HarborAccount getOrCreateAccount(BlockPos harborKey) {
        return harbors.computeIfAbsent(harborKey.asLong(), k -> new HarborAccount());
    }

    private static String itemKey(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        return id != null ? id.toString() : "unknown";
    }

    /** Lazily advances daily market recovery and shortage drift so there is zero per-tick server overhead. */
    public void syncMarketDay(BlockPos harborKey, long currentDay) {
        HarborAccount acc = getOrCreateAccount(harborKey);
        if (acc.lastDecayDay < 0L) {
            acc.lastDecayDay = currentDay;
            setDirty();
            return;
        }
        long elapsed = currentDay - acc.lastDecayDay;
        if (elapsed < 0L) {
            acc.lastDecayDay = currentDay;
            setDirty();
            return;
        }
        if (elapsed == 0L) return;

        int steps = (int) Math.min(12L, elapsed);
        boolean changed = false;
        var it = acc.pressure.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            int cur = e.getValue();
            if (cur > 0) {
                int next = Math.max(0, cur - steps * 2);
                if (next == 0) it.remove();
                else e.setValue(next);
                changed = true;
            } else if (cur < 0) {
                int next = Math.min(0, cur + steps);
                if (next == 0) it.remove();
                else e.setValue(next);
                changed = true;
            }
        }
        acc.lastDecayDay = currentDay;
        if (changed) setDirty();
    }

    /**
     * Returns net percentage modifier for selling {@code item} at {@code harborKey}:
     * ranges from -30 (oversupplied) to +25 (shortage).
     */
    public int getDemandPercentDelta(BlockPos harborKey, Item item, long currentDay) {
        syncMarketDay(harborKey, currentDay);
        HarborAccount acc = getOrCreateAccount(harborKey);
        String key = itemKey(item);
        int p = acc.pressure.getOrDefault(key, 0);
        if (p == 0) {
            // Deterministic rotating local shortage (+10% to +25%) based on harbor + item + 2-day cycle
            long seed = harborKey.asLong() * 31L + key.hashCode() * 17L + (currentDay / 2L) * 131L;
            int roll = Math.floorMod((int) (seed ^ (seed >>> 16)), 10);
            if (roll == 0) return 25;
            if (roll == 1) return 15;
            if (roll == 2) return 10;
            return 0;
        }
        return Math.max(-30, Math.min(25, -p * 5));
    }

    /** Records a player sale at this harbor, nudging supply pressure upward (saturating repeated spam up to -30%). */
    public void recordSale(BlockPos harborKey, Item item, int batchesSold, long currentDay) {
        syncMarketDay(harborKey, currentDay);
        HarborAccount acc = getOrCreateAccount(harborKey);
        String key = itemKey(item);
        int cur = acc.pressure.getOrDefault(key, 0);
        int next = Math.min(6, cur + Math.max(1, batchesSold));
        acc.pressure.put(key, next);
        setDirty();
    }

    // --- Daily Export Stock Caps (prevents infinite buy-teleport-sell exploits) ---

    public static int getMaxDailyStock(int harborLevel, HarborSpecialization spec) {
        int base = 4 + Math.max(1, harborLevel) * 2; // Lv1=6, Lv2=8, Lv3=10, Lv4=12, Lv5=14
        if (spec == HarborSpecialization.GUILD_DEPOT) base += 4;
        return base;
    }

    private void syncStockDay(HarborAccount acc, long currentDay) {
        if (acc.lastStockDay != currentDay) {
            acc.dailyBought.clear();
            acc.lastStockDay = currentDay;
            setDirty();
        }
    }

    public int getRemainingStock(BlockPos harborKey, Item item, int harborLevel, HarborSpecialization spec, long currentDay) {
        HarborAccount acc = getOrCreateAccount(harborKey);
        syncStockDay(acc, currentDay);
        int max = getMaxDailyStock(harborLevel, spec);
        int bought = acc.dailyBought.getOrDefault(itemKey(item), 0);
        return Math.max(0, max - bought);
    }

    public void consumeStock(BlockPos harborKey, Item item, int batches, long currentDay) {
        if (batches <= 0) return;
        HarborAccount acc = getOrCreateAccount(harborKey);
        syncStockDay(acc, currentDay);
        String key = itemKey(item);
        acc.dailyBought.put(key, acc.dailyBought.getOrDefault(key, 0) + batches);
        setDirty();
    }

    /**
     * Computes final Doubloon sell payout per single trade batch using ADDITIVE modifiers + strict profit/loss guardrails
     * so players can neither print runaway infinite profits nor suffer unfair catastrophic losses.
     */
    public static int computeBalancedSellPrice(
            MaritimeTradeRegion targetRegion,
            HarborSpecialization spec,
            MaritimeMarketEvent activeEvent,
            PortExchangeCatalog.ExchangeEntry entry,
            int demandDelta,
            int distanceBonusPct
    ) {
        int base = entry.getRegionalSellBase(targetRegion);
        int eventPct = (activeEvent != null && activeEvent.appliesTo(new net.minecraft.world.item.ItemStack(entry.item()), targetRegion))
                ? activeEvent.getBonusPercent() : 0;
        int freePortPct = (spec == HarborSpecialization.FREE_PORT) ? 20 : 0;

        // Additive bonuses, strictly clamped to [-30%, +75%]
        int totalModPct = Math.max(-30, Math.min(75, demandDelta + distanceBonusPct + eventPct + freePortPct));
        int raw = Math.max(1, (int) Math.round(base * (100.0D + totalModPct) / 100.0D));

        int buyCost = entry.buyCostDbl();
        if (entry.isHighDemandIn(targetRegion)) {
            int minFloor = Math.max(buyCost + 1, (int) Math.ceil(buyCost * 1.15D));
            int maxCeil  = Math.max(buyCost + 2, (int) Math.round(buyCost * 2.60D));
            return Math.max(minFloor, Math.min(maxCeil, raw));
        }
        if (targetRegion == entry.exportRegion()) {
            // Home export port: gentle 15-30% restocking fee, strictly < buyCost when buyCost >= 2 (impossible to flip)
            int minFloor = Math.max(1, (int) Math.round(buyCost * 0.70D));
            int maxCeil  = buyCost >= 2 ? (buyCost - 1) : 1;
            return Math.max(minFloor, Math.min(maxCeil, raw));
        }
        // Neutral port: safe -15% floor to +55% ceiling
        int minFloor = Math.max(1, (int) Math.round(buyCost * 0.85D));
        int maxCeil  = Math.max(buyCost + 1, (int) Math.round(buyCost * 1.55D));
        return Math.max(minFloor, Math.min(maxCeil, raw));
    }

    public int computeSellPricePerBatch(
            BlockPos harborKey,
            MaritimeTradeRegion targetRegion,
            HarborSpecialization spec,
            MaritimeMarketEvent activeEvent,
            PortExchangeCatalog.ExchangeEntry entry,
            int distanceBonusPct,
            long currentDay
    ) {
        int demandDelta = getDemandPercentDelta(harborKey, entry.item(), currentDay);
        return computeBalancedSellPrice(targetRegion, spec, activeEvent, entry, demandDelta, distanceBonusPct);
    }

    // --- Harbor Treasury & Daily Port Tariffs ---

    public static int getMaxPendingTariffs(int harborLevel) {
        return 16 * Math.max(1, harborLevel);
    }

    public void syncDailyTariffs(BlockPos harborKey, int harborLevel, HarborSpecialization spec, long currentDay) {
        HarborAccount acc = getOrCreateAccount(harborKey);
        if (acc.lastTariffDay < 0L) {
            acc.lastTariffDay = currentDay;
            setDirty();
            return;
        }
        long days = currentDay - acc.lastTariffDay;
        if (days < 0L) {
            acc.lastTariffDay = currentDay;
            setDirty();
            return;
        }
        if (days == 0L) return;

        double dailyRate = 4.0D * Math.max(1, harborLevel);
        if (spec == HarborSpecialization.FREE_PORT) dailyRate *= 1.35D;
        else if (spec == HarborSpecialization.GUILD_DEPOT) dailyRate *= 1.20D;

        int cap = getMaxPendingTariffs(harborLevel);
        int add = (int) Math.round(dailyRate * Math.min(7L, days));
        acc.pendingTariffs = Math.min(cap, acc.pendingTariffs + add);
        acc.lastTariffDay = currentDay;
        setDirty();
    }

    public int getTreasury(BlockPos harborKey) {
        return getOrCreateAccount(harborKey).treasury;
    }

    public int getPendingTariffs(BlockPos harborKey) {
        return getOrCreateAccount(harborKey).pendingTariffs;
    }

    public void depositTreasury(BlockPos harborKey, int amount) {
        if (amount <= 0) return;
        HarborAccount acc = getOrCreateAccount(harborKey);
        acc.treasury = Math.min(99999, acc.treasury + amount);
        setDirty();
    }

    public int withdrawTreasury(BlockPos harborKey, int requested) {
        if (requested <= 0) return 0;
        HarborAccount acc = getOrCreateAccount(harborKey);
        int taken = Math.min(acc.treasury, requested);
        if (taken > 0) {
            acc.treasury -= taken;
            setDirty();
        }
        return taken;
    }

    /** Drains and clears all Doubloons from a harbor/customs treasury (used when the block is broken so coins are never lost). */
    public int drainTreasury(BlockPos harborKey) {
        HarborAccount acc = harbors.get(harborKey.asLong());
        if (acc == null || acc.treasury <= 0) return 0;
        int amount = acc.treasury;
        acc.treasury = 0;
        acc.pendingTariffs = 0;
        setDirty();
        return amount;
    }

    /**
     * Migrates any Doubloons previously deposited in a standalone Customs House at {@code standalonePos}
     * into a newly linked harbor treasury at {@code linkedHarborPos} (respecting the 99,999 cap).
     */
    public int migrateStandaloneTreasury(BlockPos standalonePos, BlockPos linkedHarborPos) {
        if (standalonePos.equals(linkedHarborPos)) return 0;
        HarborAccount src = harbors.get(standalonePos.asLong());
        if (src == null || src.treasury <= 0) return 0;
        HarborAccount dst = getOrCreateAccount(linkedHarborPos);
        int room = Math.max(0, 99999 - dst.treasury);
        int moved = Math.min(src.treasury, room);
        if (moved > 0) {
            src.treasury -= moved;
            dst.treasury += moved;
            setDirty();
        }
        return moved;
    }

    public int collectTariffsIntoTreasury(BlockPos harborKey) {
        HarborAccount acc = getOrCreateAccount(harborKey);
        int room = Math.max(0, 99999 - acc.treasury);
        int moved = Math.min(acc.pendingTariffs, room);
        if (moved > 0) {
            acc.pendingTariffs -= moved;
            acc.treasury += moved;
            setDirty();
        }
        return moved;
    }

    // --- Voyage Cargo Insurance (uses monotonic gameTime so sleeping & /time set never corrupt coverage!) ---

    public boolean hasActiveInsurance(UUID playerId, long gameTime) {
        InsurancePolicy pol = policies.get(playerId);
        return pol != null && pol.expiresDayTime() > gameTime;
    }

    @Nullable
    public InsurancePolicy getPolicy(UUID playerId, long gameTime) {
        InsurancePolicy pol = policies.get(playerId);
        if (pol != null && pol.expiresDayTime() <= gameTime) {
            policies.remove(playerId);
            setDirty();
            return null;
        }
        return pol;
    }

    public void activateInsurance(UUID playerId, BlockPos homeHarbor, long currentGameTime) {
        policies.put(playerId, new InsurancePolicy(homeHarbor.immutable(), currentGameTime + INSURANCE_DURATION_TICKS));
        setDirty();
    }

    /**
     * Finds an actively insured {@link ServerPlayer} aboard the sinking vessel (preferring passengers,
     * then falling back to the nearest insured player within 24 blocks so multiplayer crews never miss a payout).
     */
    @Nullable
    public ServerPlayer findInsuredPlayer(ServerLevel level, net.minecraft.world.entity.Entity vessel) {
        long now = level.getGameTime();
        for (net.minecraft.world.entity.Entity p : vessel.getPassengers()) {
            if (p instanceof ServerPlayer sp && hasActiveInsurance(sp.getUUID(), now)) {
                return sp;
            }
        }
        ServerPlayer nearest = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer sp : level.getEntitiesOfClass(ServerPlayer.class, vessel.getBoundingBox().inflate(24.0D))) {
            if (!hasActiveInsurance(sp.getUUID(), now)) continue;
            double d = sp.distanceToSqr(vessel);
            if (d <= 24.0D * 24.0D && d < bestDist) {
                bestDist = d;
                nearest = sp;
            }
        }
        return nearest;
    }

    /** Returns true only when damage came from a hostile mob/Corsair or non-player Cannonball (prevents cactus/self-break exploits). */
    public static boolean isHostileCorsairLoss(net.minecraft.world.damagesource.DamageSource source) {
        if (source == null) return false;
        if (source.getEntity() instanceof net.minecraft.world.entity.player.Player) return false;
        return source.getDirectEntity() instanceof com.lexovian.currentsoftrade.entity.CannonballEntity
                || source.getEntity() instanceof net.minecraft.world.entity.monster.Enemy;
    }

    /**
     * Triggers an insurance payout into the insured player's home harbor treasury when Corsairs sink their vessel
     * (or directly to the player if the home harbor/customs house was moved or broken).
     * Empty vessels refund only the premium (12 Dbl) so empty-boat farming is impossible; loaded cargo pays 60% (24–120 Dbl).
     */
    public int claimCorsairLossInsurance(ServerLevel level, ServerPlayer player, int lostCargoValueDbl) {
        InsurancePolicy pol = getPolicy(player.getUUID(), level.getGameTime());
        if (pol == null) return 0;
        int payout = lostCargoValueDbl <= 0
                ? INSURANCE_COST_DBL
                : Math.max(INSURANCE_MIN_PAYOUT, Math.min(INSURANCE_MAX_PAYOUT, (int) Math.round(lostCargoValueDbl * 0.60D)));
        ServerLevel overworld = level.getServer().overworld();
        BlockPos homePos = pol.homeHarbor();
        boolean homeIntact = !overworld.isLoaded(homePos)
                || overworld.getBlockEntity(homePos) instanceof com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity
                || overworld.getBlockState(homePos).is(com.lexovian.currentsoftrade.CurrentsofTrade.PORT_EXCHANGE.get());
        if (homeIntact) {
            depositTreasury(homePos, payout);
        } else {
            int rem = payout;
            while (rem > 0) {
                int give = Math.min(64, rem);
                net.minecraft.world.item.ItemStack coins = new net.minecraft.world.item.ItemStack(
                        com.lexovian.currentsoftrade.CurrentsofTrade.DOUBLOON.get(), give);
                if (!player.getInventory().add(coins)) {
                    player.drop(coins, false);
                }
                rem -= give;
            }
            player.inventoryMenu.broadcastChanges();
        }
        policies.remove(player.getUUID());
        setDirty();
        player.displayClientMessage(Component.translatable("message.currents_of_trade.insurance_payout", payout), false);
        return payout;
    }

    // --- NBT Persistence ---

    public static HarborEconomyData load(CompoundTag tag, HolderLookup.Provider registries) {
        HarborEconomyData data = new HarborEconomyData();
        if (tag.contains("Harbors", Tag.TAG_LIST)) {
            ListTag list = tag.getList("Harbors", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag h = list.getCompound(i);
                long key = h.getLong("Pos");
                HarborAccount acc = new HarborAccount();
                acc.treasury = h.getInt("Treasury");
                acc.pendingTariffs = h.getInt("Tariffs");
                acc.lastTariffDay = h.getLong("LastTariffDay");
                acc.lastDecayDay = h.getLong("LastDecayDay");
                acc.lastStockDay = h.getLong("LastStockDay");
                if (h.contains("Pressure", Tag.TAG_COMPOUND)) {
                    CompoundTag pTag = h.getCompound("Pressure");
                    for (String k : pTag.getAllKeys()) {
                        acc.pressure.put(k, pTag.getInt(k));
                    }
                }
                if (h.contains("DailyBought", Tag.TAG_COMPOUND)) {
                    CompoundTag sTag = h.getCompound("DailyBought");
                    for (String k : sTag.getAllKeys()) {
                        acc.dailyBought.put(k, sTag.getInt(k));
                    }
                }
                data.harbors.put(key, acc);
            }
        }
        if (tag.contains("Policies", Tag.TAG_LIST)) {
            ListTag plist = tag.getList("Policies", Tag.TAG_COMPOUND);
            for (int i = 0; i < plist.size(); i++) {
                CompoundTag pt = plist.getCompound(i);
                if (pt.hasUUID("UUID")) {
                    data.policies.put(pt.getUUID("UUID"), new InsurancePolicy(BlockPos.of(pt.getLong("Harbor")), pt.getLong("Expires")));
                }
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (var e : harbors.entrySet()) {
            CompoundTag h = new CompoundTag();
            h.putLong("Pos", e.getKey());
            HarborAccount acc = e.getValue();
            h.putInt("Treasury", acc.treasury);
            h.putInt("Tariffs", acc.pendingTariffs);
            h.putLong("LastTariffDay", acc.lastTariffDay);
            h.putLong("LastDecayDay", acc.lastDecayDay);
            h.putLong("LastStockDay", acc.lastStockDay);
            CompoundTag pTag = new CompoundTag();
            for (var pe : acc.pressure.entrySet()) {
                pTag.putInt(pe.getKey(), pe.getValue());
            }
            h.put("Pressure", pTag);
            CompoundTag sTag = new CompoundTag();
            for (var se : acc.dailyBought.entrySet()) {
                sTag.putInt(se.getKey(), se.getValue());
            }
            h.put("DailyBought", sTag);
            list.add(h);
        }
        tag.put("Harbors", list);

        ListTag plist = new ListTag();
        for (var pe : policies.entrySet()) {
            CompoundTag pt = new CompoundTag();
            pt.putUUID("UUID", pe.getKey());
            pt.putLong("Harbor", pe.getValue().homeHarbor().asLong());
            pt.putLong("Expires", pe.getValue().expiresDayTime());
            plist.add(pt);
        }
        tag.put("Policies", plist);
        return tag;
    }
}
