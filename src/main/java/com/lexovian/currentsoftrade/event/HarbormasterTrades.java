package com.lexovian.currentsoftrade.event;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.BasicItemListing;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.TradeWithVillagerEvent;
import net.neoforged.neoforge.event.village.VillagerTradesEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Harbormaster villager profession trades: focuses on Doubloon <-> Emerald currency exchange,
 * ship outfitting equipment, tools, and contracts. Regional commodity &amp; crate trading lives in
 * the dedicated Port Exchange block ({@code currents_of_trade:port_exchange}).
 */
@EventBusSubscriber(modid = CurrentsofTrade.MODID)
public class HarbormasterTrades {

    private static final Map<Integer, List<VillagerTrades.ItemListing>> CACHED_LEVEL_TRADES = new HashMap<>();

    @SubscribeEvent
    public static void onVillagerTrades(VillagerTradesEvent event) {
        if (event.getType() != CurrentsofTrade.HARBORMASTER.get()) return;

        Int2ObjectMap<List<VillagerTrades.ItemListing>> trades = event.getTrades();

        // Level 1 — Novice: Provisions, charts & basic repairs
        trades.get(1).add(new BasicItemListing(new ItemStack(Items.COD, 12), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 16, 2, 0.05F));
        trades.get(1).add(new BasicItemListing(new ItemStack(Items.SALMON, 10), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 16, 2, 0.05F));
        trades.get(1).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.COMPASS, 1), new ItemStack(CurrentsofTrade.NAUTICAL_CHART.get(), 1), 12, 4, 0.05F));
        trades.get(1).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 1), 12, 4, 0.05F));
        trades.get(1).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.COIN_BUNDLE.get(), 1), 8, 4, 0.05F));

        // Level 2 — Apprentice: Naval munitions, deck tools & livestock cages
        trades.get(2).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.CANNONBALL_ITEM.get(), 4), 16, 8, 0.05F));
        trades.get(2).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.BOSUNS_WHISTLE.get(), 1), 6, 8, 0.05F));
        trades.get(2).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.ANIMAL_CAGE.get(), 1), 8, 10, 0.05F));
        trades.get(2).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.ROUTE_JOURNAL.get(), 1), 6, 8, 0.05F));

        // Level 3 — Journeyman: Shipwright upgrades & trade charters
        trades.get(3).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.TRAWL_NET.get(), 1), 6, 15, 0.05F));
        trades.get(3).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 8), new ItemStack(CurrentsofTrade.SWIVEL_HARPOON.get(), 1), 6, 15, 0.05F));
        trades.get(3).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.SALVAGE_DREDGE.get(), 1), 6, 15, 0.05F));
        trades.get(3).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TRADE_CHARTER.get(), 1), 8, 15, 0.05F));

        // Level 4 — Expert: Officer instruments & harbor gear
        trades.get(4).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 8), new ItemStack(Items.SPYGLASS, 1), new ItemStack(CurrentsofTrade.CAPTAINS_SPYGLASS.get(), 1), 4, 22, 0.05F));
        trades.get(4).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.STORM_GLASS.get(), 1), 4, 22, 0.05F));
        trades.get(4).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 10), new ItemStack(CurrentsofTrade.BRASS_ASTROLABE.get(), 1), 4, 22, 0.05F));
        trades.get(4).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 12), new ItemStack(CurrentsofTrade.GUILD_STRONGBOX.get(), 1), 4, 22, 0.05F));

        // Level 5 — Master: Ships, officer headgear & ocean relics
        trades.get(5).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 14), new ItemStack(CurrentsofTrade.CAPTAINS_TRICORNE.get(), 1), 3, 30, 0.05F));
        trades.get(5).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 24), new ItemStack(Items.OAK_BOAT, 1), new ItemStack(CurrentsofTrade.SLOOP_ITEM.get(), 1), 4, 30, 0.05F));
        trades.get(5).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 32), new ItemStack(Items.OAK_CHEST_BOAT, 1), new ItemStack(CurrentsofTrade.TRADE_BOAT_ITEM.get(), 1), 4, 30, 0.05F));
        trades.get(5).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 36), new ItemStack(Items.OAK_CHEST_BOAT, 1), new ItemStack(CurrentsofTrade.CARGO_BOAT_ITEM.get(), 1), 4, 30, 0.05F));
        trades.get(5).add(new BasicItemListing(new ItemStack(CurrentsofTrade.DOUBLOON.get(), 32), new ItemStack(Items.EMERALD, 16), new ItemStack(Items.CONDUIT, 1), 3, 30, 0.05F));

        CACHED_LEVEL_TRADES.clear();
        for (int lvl = 1; lvl <= 5; lvl++) {
            CACHED_LEVEL_TRADES.put(lvl, new ArrayList<>(trades.get(lvl)));
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide()) return;
        if (event.getTarget() instanceof Villager villager
                && villager.getVillagerData().getProfession() == CurrentsofTrade.HARBORMASTER.get()) {
            ensureCurrencySwaps(villager);
        }
    }

    @SubscribeEvent
    public static void onTradeWithVillager(TradeWithVillagerEvent event) {
        if (event.getAbstractVillager().level().isClientSide()) return;
        if (event.getAbstractVillager() instanceof Villager villager
                && villager.getVillagerData().getProfession() == CurrentsofTrade.HARBORMASTER.get()) {
            ensureCurrencySwaps(villager);
        }
    }

    public static void ensureCurrencySwaps(Villager villager) {
        if (villager.level().isClientSide()) return;
        MerchantOffers offers = villager.getOffers();
        boolean hasEmeraldToDoubloon = false;
        boolean hasDoubloonToEmerald = false;
        int xpGrantingCount = 0;

        for (MerchantOffer existing : offers) {
            if (existing.getBaseCostA().is(Items.EMERALD) && existing.getResult().is(CurrentsofTrade.DOUBLOON.get())) {
                hasEmeraldToDoubloon = true;
            } else if (existing.getBaseCostA().is(CurrentsofTrade.DOUBLOON.get()) && existing.getResult().is(Items.EMERALD)) {
                hasDoubloonToEmerald = true;
            }
            if (existing.getXp() > 0) xpGrantingCount++;
        }

        if (!hasDoubloonToEmerald) {
            offers.add(0, new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(Items.EMERALD, 2), 16, 0, 0.0F));
        }
        if (!hasEmeraldToDoubloon) {
            offers.add(0, new MerchantOffer(new ItemCost(Items.EMERALD, 2), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 16, 0, 0.0F));
        }

        if (xpGrantingCount < 2) {
            if (xpGrantingCount == 0) {
                offers.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 1), 12, 4, 0.05F));
                xpGrantingCount++;
            }
            if (xpGrantingCount == 1) {
                offers.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.COIN_BUNDLE.get(), 1), 8, 4, 0.05F));
            }
        }

        int currentLevel = Math.min(5, Math.max(1, villager.getVillagerData().getLevel()));
        int bonusLevel = villager.getPersistentData().getInt("HarbormasterBonusLevel");
        if (bonusLevel < currentLevel) {
            for (int lvl = bonusLevel + 1; lvl <= currentLevel; lvl++) {
                List<VillagerTrades.ItemListing> pool = CACHED_LEVEL_TRADES.get(lvl);
                if (pool == null || pool.isEmpty()) continue;
                List<VillagerTrades.ItemListing> shuffled = new ArrayList<>(pool);
                Collections.shuffle(shuffled, new java.util.Random((long) villager.getId() * 31L + lvl * 137L));
                for (VillagerTrades.ItemListing listing : shuffled) {
                    MerchantOffer candidate = listing.getOffer(villager, villager.getRandom());
                    if (candidate != null && !hasEquivalentOffer(offers, candidate)) {
                        offers.add(candidate);
                        break;
                    }
                }
            }
            villager.getPersistentData().putInt("HarbormasterBonusLevel", currentLevel);
        }
    }

    private static boolean hasEquivalentOffer(MerchantOffers offers, MerchantOffer candidate) {
        ItemStack candA = candidate.getBaseCostA();
        ItemStack candRes = candidate.getResult();
        for (MerchantOffer existing : offers) {
            if (ItemStack.isSameItem(existing.getBaseCostA(), candA) && ItemStack.isSameItem(existing.getResult(), candRes)) {
                return true;
            }
        }
        return false;
    }
}
