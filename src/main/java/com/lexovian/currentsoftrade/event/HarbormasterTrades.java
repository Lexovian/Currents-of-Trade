package com.lexovian.currentsoftrade.event;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Trade tables for the Harbormaster villager profession.
 *
 * <p>Integrates dynamic regional pricing across maritime trade regions (Arid, Cold, Tropical, Temperate).
 * Merchants offer local surplus exports at heavy discounts and pay 1.5x - 2.0x Doubloons for high-demand
 * foreign commodities, establishing the Maritime Silk Road arbitrage gameplay.
 */
@EventBusSubscriber(modid = CurrentsofTrade.MODID)
public class HarbormasterTrades {

    private static final Map<Integer, List<BiFunction<MaritimeTradeRegion, RandomSource, MerchantOffer>>> TRADES_BY_LEVEL = new HashMap<>();

    private static MerchantOffer offer(ItemStack cost, ItemStack result, int maxUses, int xp, float mult) {
        return new MerchantOffer(new ItemCost(cost.getItem(), cost.getCount()), result, maxUses, xp, mult);
    }

    private static MerchantOffer offer(ItemStack costA, ItemStack costB, ItemStack result, int maxUses, int xp, float mult) {
        return new MerchantOffer(new ItemCost(costA.getItem(), costA.getCount()), Optional.of(new ItemCost(costB.getItem(), costB.getCount())), result, maxUses, xp, mult);
    }

    private static void addTrade(int level, BiFunction<MaritimeTradeRegion, RandomSource, MerchantOffer> trade) {
        TRADES_BY_LEVEL.computeIfAbsent(level, k -> new ArrayList<>()).add(trade);
    }

    private static void addTrade(int level, MerchantOffer offer) {
        addTrade(level, (region, rng) -> offer);
    }

    private static boolean tradesInitialized = false;

    private static synchronized void ensureTradesInitialized() {
        if (tradesInitialized) return;
        tradesInitialized = true;

        // ══════════════════════════════════════════════════════════════════════════════
        // Level 1 — Novice: Currency swaps, charts, repair kits & coastal provisions
        // ══════════════════════════════════════════════════════════════════════════════
        addTrade(1, offer(new ItemStack(Items.COD, 12), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 16, 2, 0.05F));
        addTrade(1, offer(new ItemStack(Items.SALMON, 10), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 16, 2, 0.05F));
        addTrade(1, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(CurrentsofTrade.NAUTICAL_CHART.get(), 2), 12, 2, 0.05F));
        addTrade(1, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 2), 12, 3, 0.05F));
        addTrade(1, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.NAVIGATION_BUOY_ITEM.get(), 4), 12, 3, 0.05F));
        addTrade(1, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.MOORING_BOLLARD_ITEM.get(), 2), 10, 3, 0.05F));
        addTrade(1, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(CurrentsofTrade.CANNONBALL_ITEM.get(), 6), 16, 2, 0.05F));

        // ══════════════════════════════════════════════════════════════════════════════
        // Level 2 — Apprentice: Harbor infrastructure, munitions & shipboard tools
        // ══════════════════════════════════════════════════════════════════════════════
        addTrade(2, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.ROUTE_JOURNAL.get(), 1), 6, 6, 0.05F));
        addTrade(2, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CHART_TABLE_ITEM.get(), 1), 6, 6, 0.05F));
        addTrade(2, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.HARBOR_BELL_ITEM.get(), 1), 6, 8, 0.05F));
        addTrade(2, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.TRAWL_NET.get(), 1), 8, 8, 0.05F));
        addTrade(2, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SALVAGE_DREDGE.get(), 1), 6, 8, 0.05F));
        addTrade(2, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.CANNONBALL_ITEM.get(), 12), 12, 6, 0.05F));

        // ══════════════════════════════════════════════════════════════════════════════
        // Level 3 — Journeyman: Naval optics, defensive hardware & trade vessels
        // ══════════════════════════════════════════════════════════════════════════════
        addTrade(3, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.CAPTAINS_SPYGLASS.get(), 1), 4, 12, 0.05F));
        addTrade(3, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.BOSUNS_WHISTLE.get(), 1), 4, 12, 0.05F));
        addTrade(3, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.SWIVEL_HARPOON.get(), 1), 6, 14, 0.05F));
        addTrade(3, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.STORM_GLASS.get(), 1), 6, 12, 0.05F));
        addTrade(3, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.BRASS_ASTROLABE.get(), 1), 6, 12, 0.05F));
        addTrade(3, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 8), new ItemStack(CurrentsofTrade.SLOOP_ITEM.get(), 1), 3, 15, 0.05F));

        // ══════════════════════════════════════════════════════════════════════════════
        // Level 4 — Expert: Heavy cargo hulls, lighthouses & customs blocks
        // ══════════════════════════════════════════════════════════════════════════════
        addTrade(4, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 12), new ItemStack(CurrentsofTrade.CARGO_BOAT_ITEM.get(), 1), 3, 18, 0.05F));
        addTrade(4, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 10), new ItemStack(CurrentsofTrade.LIGHTHOUSE_ITEM.get(), 1), 4, 18, 0.05F));
        addTrade(4, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 8), new ItemStack(CurrentsofTrade.PORT_EXCHANGE_ITEM.get(), 1), 4, 16, 0.05F));
        addTrade(4, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.ANIMAL_CAGE.get(), 1), 6, 14, 0.05F));
        addTrade(4, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.TRADE_CHARTER.get(), 1), 6, 14, 0.05F));
        addTrade(4, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 8), new ItemStack(CurrentsofTrade.COIN_BUNDLE.get(), 1), 16, 10, 0.05F));

        // ══════════════════════════════════════════════════════════════════════════════
        // Level 5 — Master: Flagships, Captain's Tricorne & Guild Ledgers
        // ══════════════════════════════════════════════════════════════════════════════
        addTrade(5, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 18), new ItemStack(CurrentsofTrade.BRIG_ITEM.get(), 1), 2, 25, 0.05F));
        addTrade(5, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 28), new ItemStack(CurrentsofTrade.GALLEON_ITEM.get(), 1), 2, 30, 0.05F));
        addTrade(5, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 16), new ItemStack(CurrentsofTrade.CAPTAINS_TRICORNE.get(), 1), 2, 25, 0.05F));
        addTrade(5, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 12), new ItemStack(CurrentsofTrade.TRADE_LEDGER.get(), 1), 3, 20, 0.05F));
        addTrade(5, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.CAPTAINS_PIPE.get(), 1), 4, 18, 0.05F));
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getTarget() instanceof Villager villager) {
            if (villager.getVillagerData().profession().is(CurrentsofTrade.HARBORMASTER.getKey())) {
                ensureTrades(villager);
            }
        }
    }

    @SubscribeEvent
    public static void onTradeWithVillager(TradeWithVillagerEvent event) {
        if (event.getAbstractVillager().level().isClientSide()) return;
        if (event.getAbstractVillager() instanceof Villager villager) {
            if (villager.getVillagerData().profession().is(CurrentsofTrade.HARBORMASTER.getKey())) {
                ensureTrades(villager);
            }
        }
    }

    private static void ensureCurrencySwaps(MerchantOffers offers) {
        boolean hasEmeraldToDoubloon = false;
        boolean hasDoubloonToEmerald = false;
        for (MerchantOffer existing : offers) {
            if (existing.getBaseCostA().is(Items.EMERALD) && existing.getResult().is(CurrentsofTrade.DOUBLOON.get())) {
                hasEmeraldToDoubloon = true;
            } else if (existing.getBaseCostA().is(CurrentsofTrade.DOUBLOON.get()) && existing.getResult().is(Items.EMERALD)) {
                hasDoubloonToEmerald = true;
            }
        }
        if (!hasDoubloonToEmerald) {
            offers.add(0, offer(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(Items.EMERALD, 2), 16, 0, 0.0F));
        }
        if (!hasEmeraldToDoubloon) {
            offers.add(0, offer(new ItemStack(Items.EMERALD, 2), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 16, 0, 0.0F));
        }
    }

    public static void ensureTrades(Villager villager) {
        if (villager.level().isClientSide()) return;
        if (!villager.getVillagerData().profession().is(CurrentsofTrade.HARBORMASTER.getKey())) return;
        ensureTradesInitialized();
        int level = villager.getVillagerData().level();
        CompoundTag persistent = villager.getPersistentData();
        int unlockedLevel = persistent.getIntOr("HarbormasterUnlockedLevel", 0);
        MerchantOffers offers = villager.getOffers();

        if (offers.isEmpty()) {
            unlockedLevel = 0;
        }

        // Always guarantee the first 2 trades are the 0-XP currency swaps
        ensureCurrencySwaps(offers);

        // If a pre-existing Level 1 Harbormaster has fewer than 2 XP-granting trades, top up Level 1
        int xpGrantingCount = 0;
        for (MerchantOffer existing : offers) {
            if (existing.getXp() > 0) {
                xpGrantingCount++;
            }
        }
        if (unlockedLevel >= 1 && xpGrantingCount < 3) {
            MaritimeTradeRegion region = MaritimeTradeRegion.fromEntity(villager);
            List<BiFunction<MaritimeTradeRegion, RandomSource, MerchantOffer>> lvl1Pool = TRADES_BY_LEVEL.get(1);
            if (lvl1Pool != null && !lvl1Pool.isEmpty()) {
                List<BiFunction<MaritimeTradeRegion, RandomSource, MerchantOffer>> copy = new ArrayList<>(lvl1Pool);
                java.util.Random rng = new java.util.Random(villager.getId() * 31L + 101L);
                Collections.shuffle(copy, rng);
                RandomSource mcRng = villager.getRandom();
                for (int i = 0; i < copy.size() && xpGrantingCount < 3; i++) {
                    MerchantOffer candidate = copy.get(i).apply(region, mcRng);
                    if (candidate != null && !hasEquivalentOffer(offers, candidate)) {
                        offers.add(candidate);
                        xpGrantingCount++;
                    }
                }
            }
        }

        if (unlockedLevel < level) {
            MaritimeTradeRegion region = MaritimeTradeRegion.fromEntity(villager);
            for (int lvl = unlockedLevel + 1; lvl <= Math.min(level, 5); lvl++) {
                List<BiFunction<MaritimeTradeRegion, RandomSource, MerchantOffer>> available = TRADES_BY_LEVEL.get(lvl);
                if (available != null && !available.isEmpty()) {
                    List<BiFunction<MaritimeTradeRegion, RandomSource, MerchantOffer>> copy = new ArrayList<>(available);
                    // Deterministic shuffle per villager and level
                    java.util.Random rng = new java.util.Random(villager.getId() * 31L + lvl * 101L);
                    Collections.shuffle(copy, rng);
                    RandomSource mcRng = villager.getRandom();
                    int added = 0;
                    for (int i = 0; i < copy.size() && added < 3; i++) {
                        MerchantOffer off = copy.get(i).apply(region, mcRng);
                        if (off != null && !hasEquivalentOffer(offers, off)) {
                            offers.add(off);
                            added++;
                        }
                    }
                }
            }
            persistent.putInt("HarbormasterUnlockedLevel", level);
        }
    }

    private static boolean hasEquivalentOffer(MerchantOffers offers, MerchantOffer candidate) {
        ItemStack candA = candidate.getBaseCostA();
        ItemStack candRes = candidate.getResult();
        for (MerchantOffer existing : offers) {
            ItemStack exA = existing.getBaseCostA();
            ItemStack exRes = existing.getResult();
            if (ItemStack.isSameItem(exA, candA) && ItemStack.isSameItem(exRes, candRes)) {
                return true;
            }
            boolean isCurrencySwap = (exA.is(Items.EMERALD) && exRes.is(CurrentsofTrade.DOUBLOON.get()))
                    || (exA.is(CurrentsofTrade.DOUBLOON.get()) && exRes.is(Items.EMERALD));
            if (!isCurrencySwap && ItemStack.isSameItem(exA, candRes) && ItemStack.isSameItem(exRes, candA)) {
                return true;
            }
        }
        return false;
    }
}
