package com.lexovian.currentsoftrade.world.market;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import com.lexovian.currentsoftrade.compat.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Authoritative maritime commodity & cargo crate catalog for the Port Exchange.
 * Covers all 33 trade commodities + 6 bulk cargo crates with regional export/demand rules,
 * Harbor Level unlocks, origin-coordinate stamping for Long-Haul bonuses, and Cargo Heat calculation.
 */
public final class PortExchangeCatalog {

    public static final String TAG_ORIGIN_X = "CotOriginX";
    public static final String TAG_ORIGIN_Z = "CotOriginZ";
    public static final String TAG_ORIGIN_REGION = "CotOriginRegion";

    public enum StallCategory {
        SPICE("spice_stall", 0xFFD06A2A),
        LUXURY("luxury_stall", 0xFF8E52B8),
        RELIC("relic_stall", 0xFF28969A);

        private final String id;
        private final int accentColor;

        StallCategory(String id, int accentColor) {
            this.id = id;
            this.accentColor = accentColor;
        }

        public String getId() { return id; }
        public int getAccentColor() { return accentColor; }

        public static StallCategory byId(String id) {
            if (id != null) {
                for (StallCategory c : values()) {
                    if (c.id.equalsIgnoreCase(id)) return c;
                }
            }
            return SPICE;
        }
    }

    public record ExchangeEntry(
            Supplier<? extends Item> itemSupplier,
            StallCategory category,
            MaritimeTradeRegion exportRegion,
            Set<MaritimeTradeRegion> demandRegions,
            int minHarborLevel,
            int buyCostDbl,
            int buyQty,
            int baseSellDbl,
            int sellQty
    ) {
        public Item item() {
            return itemSupplier.get();
        }

        public boolean isHighDemandIn(MaritimeTradeRegion region) {
            return demandRegions.contains(region);
        }

        /**
         * Balanced regional base sell price per sellQty BEFORE Supply/Demand, Distance, and Market Event modifiers.
         * - High Demand region: ~1.5x to 1.85x of buy cost
         * - Neutral region: ~1.15x of buy cost (modest profit, no unfair loss)
         * - Home Export region: ~0.80x of buy cost (gentle restocking fee, prevents same-port flipping)
         */
        public int getRegionalSellBase(MaritimeTradeRegion targetRegion) {
            if (isHighDemandIn(targetRegion)) {
                int cap = Math.max(buyCostDbl + 2, (int) Math.round(buyCostDbl * 1.85D));
                return Math.min(cap, Math.max(buyCostDbl + 1, baseSellDbl));
            }
            if (targetRegion == exportRegion) {
                return Math.max(1, (int) Math.round(buyCostDbl * 0.80D));
            }
            return Math.max(buyCostDbl, (int) Math.round(buyCostDbl * 1.15D));
        }
    }

    private static final List<ExchangeEntry> ENTRIES = List.of(
            // --- SPICE & PROVISIONS STALL (17 goods: crates, spices, teas, aromatics, resins) ---
            new ExchangeEntry(CurrentsofTrade.FISH_CRATE,         StallCategory.SPICE,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),    1, 2, 1, 5, 1),
            new ExchangeEntry(CurrentsofTrade.SALT_CRATE,         StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.TROPICAL, MaritimeTradeRegion.COLD),    1, 3, 1, 7, 1),
            new ExchangeEntry(CurrentsofTrade.COCOA_CRATE,        StallCategory.SPICE,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),   1, 2, 1, 5, 1),
            new ExchangeEntry(CurrentsofTrade.SUGAR_CRATE,        StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),   1, 2, 1, 5, 1),
            new ExchangeEntry(CurrentsofTrade.SPICE_CRATE,        StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),   2, 6, 1, 14, 1),
            new ExchangeEntry(CurrentsofTrade.SALT_POUCH,         StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.TROPICAL, MaritimeTradeRegion.TEMPERATE), 1, 1, 4, 2, 4),
            new ExchangeEntry(CurrentsofTrade.SPICE_SACK,         StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     1, 1, 2, 4, 2),
            new ExchangeEntry(CurrentsofTrade.VANILLA_BUNDLE,     StallCategory.SPICE,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     1, 1, 2, 6, 2),
            new ExchangeEntry(CurrentsofTrade.TEA_BRICK,          StallCategory.SPICE,  MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.ARID),          1, 2, 2, 6, 2),
            new ExchangeEntry(CurrentsofTrade.FRANKINCENSE_TEARS, StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     2, 2, 2, 8, 2),
            new ExchangeEntry(CurrentsofTrade.CACAO_ELIXIR,       StallCategory.SPICE,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.COLD),          2, 3, 1, 8, 1),
            new ExchangeEntry(CurrentsofTrade.CINNAMON_QUILLS,    StallCategory.SPICE,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     2, 2, 2, 8, 2),
            new ExchangeEntry(CurrentsofTrade.CLOVE_JAR,          StallCategory.SPICE,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     2, 2, 2, 8, 2),
            new ExchangeEntry(CurrentsofTrade.AMBER_VIAL,         StallCategory.SPICE,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TEMPERATE),     2, 3, 1, 9, 1),
            new ExchangeEntry(CurrentsofTrade.SAFFRON_BUNDLE,     StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     3, 3, 2, 9, 2),
            new ExchangeEntry(CurrentsofTrade.MYRRH_RESIN,        StallCategory.SPICE,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     4, 3, 2, 10, 2),
            new ExchangeEntry(CurrentsofTrade.AMBERGRIS_CHUNK,    StallCategory.SPICE,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      4, 4, 1, 12, 1),

            // --- TEXTILE & LUXURY STALL (10 goods: silks, velvets, dyes, pelts, porcelain, glass) ---
            new ExchangeEntry(CurrentsofTrade.WOOL_BALE,          StallCategory.LUXURY, MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      1, 2, 1, 5, 1),
            new ExchangeEntry(CurrentsofTrade.SANDALWOOD,         StallCategory.LUXURY, MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.TEMPERATE, MaritimeTradeRegion.ARID),     2, 2, 2, 8, 2),
            new ExchangeEntry(CurrentsofTrade.SILK_BALE,          StallCategory.LUXURY, MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TROPICAL),      2, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.FINE_PORCELAIN,     StallCategory.LUXURY, MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      2, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.ERMINE_PELT,        StallCategory.LUXURY, MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      2, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.DRAGONS_BLOOD_RESIN,StallCategory.LUXURY, MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE), 3, 3, 1, 10, 1),
            new ExchangeEntry(CurrentsofTrade.TYRIAN_PURPLE,      StallCategory.LUXURY, MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      3, 4, 1, 10, 1),
            new ExchangeEntry(CurrentsofTrade.INDIGO_DYE_CAKE,    StallCategory.LUXURY, MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     3, 3, 2, 10, 2),
            new ExchangeEntry(CurrentsofTrade.VELVET_BOLT,        StallCategory.LUXURY, MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      3, 4, 1, 10, 1),
            new ExchangeEntry(CurrentsofTrade.VENETIAN_GLASS,     StallCategory.LUXURY, MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      4, 4, 1, 11, 1),

            // --- RELICS & CURIOS STALL (12 goods: fossils, carvings, gems, metals, royal treasures) ---
            new ExchangeEntry(CurrentsofTrade.AMMONITE_FOSSIL,    StallCategory.RELIC,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL, MaritimeTradeRegion.TEMPERATE), 1, 3, 1, 6, 1),
            new ExchangeEntry(CurrentsofTrade.RED_CORAL_BRANCH,   StallCategory.RELIC,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.COLD),          2, 3, 1, 10, 1),
            new ExchangeEntry(CurrentsofTrade.SCRIMSHAW_CARVING,  StallCategory.RELIC,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      2, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.LAPIS_SCARAB,       StallCategory.RELIC,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     2, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.EBONY_CARVING,      StallCategory.RELIC,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     3, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.TURQUOISE_AMULET,   StallCategory.RELIC,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TEMPERATE),     3, 4, 1, 11, 1),
            new ExchangeEntry(CurrentsofTrade.SILVER_GOBLET,      StallCategory.RELIC,  MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      3, 4, 1, 12, 1),
            new ExchangeEntry(CurrentsofTrade.MALACHITE_BOX,      StallCategory.RELIC,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL),      3, 4, 1, 12, 1),
            new ExchangeEntry(CurrentsofTrade.LUMINOUS_PEARL,     StallCategory.RELIC,  MaritimeTradeRegion.TEMPERATE, EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.COLD, MaritimeTradeRegion.TROPICAL), 4, 6, 1, 14, 1),
            new ExchangeEntry(CurrentsofTrade.JADE_FIGURINE,      StallCategory.RELIC,  MaritimeTradeRegion.TROPICAL,  EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TEMPERATE),     4, 5, 1, 14, 1),
            new ExchangeEntry(CurrentsofTrade.NARWHAL_IVORY,      StallCategory.RELIC,  MaritimeTradeRegion.COLD,      EnumSet.of(MaritimeTradeRegion.ARID, MaritimeTradeRegion.TROPICAL, MaritimeTradeRegion.TEMPERATE), 5, 5, 1, 14, 1),
            new ExchangeEntry(CurrentsofTrade.DAMASCUS_STEEL,     StallCategory.RELIC,  MaritimeTradeRegion.ARID,      EnumSet.of(MaritimeTradeRegion.COLD, MaritimeTradeRegion.TROPICAL),      5, 5, 1, 14, 1)
    );

    private PortExchangeCatalog() {}

    public static List<ExchangeEntry> getAll() {
        return ENTRIES;
    }

    public static List<ExchangeEntry> getExportsForRegion(MaritimeTradeRegion region, int harborLevel) {
        List<ExchangeEntry> out = new ArrayList<>();
        for (ExchangeEntry e : ENTRIES) {
            if (e.exportRegion() == region && e.minHarborLevel() <= harborLevel) {
                out.add(e);
            }
        }
        return out;
    }

    public static List<ExchangeEntry> getAllExportsForRegion(MaritimeTradeRegion region) {
        List<ExchangeEntry> out = new ArrayList<>();
        for (ExchangeEntry e : ENTRIES) {
            if (e.exportRegion() == region) {
                out.add(e);
            }
        }
        return out;
    }

    /**
     * Rolls today's rotating Buy pool (5-9 distinct items scaling with Harbor Level) for a specific Market Stall,
     * seeded deterministically by stall position + Minecraft day + category + region + Harbor Level.
     * Priority: (1) local regional exports, (2) neutral transit stock &amp; next-tier previews, (3) rare imported lots.
     */
    public static List<Integer> getDailyBuyIndices(
            BlockPos stallPos,
            StallCategory cat,
            MaritimeTradeRegion region,
            int harborLevel,
            long currentDay
    ) {
        int lvl = Math.max(1, harborLevel);
        List<Integer> tier1Local = new ArrayList<>();
        List<Integer> tier2Transit = new ArrayList<>();
        List<Integer> tier3Imported = new ArrayList<>();

        for (int i = 0; i < ENTRIES.size(); i++) {
            ExchangeEntry e = ENTRIES.get(i);
            if (e.category() != cat) continue;
            if (e.exportRegion() == region && e.minHarborLevel() <= lvl) {
                tier1Local.add(i);
            } else if (!e.isHighDemandIn(region) && e.minHarborLevel() <= lvl + 1) {
                tier2Transit.add(i);
            } else if (e.minHarborLevel() <= lvl + 2) {
                tier3Imported.add(i);
            }
        }
        // Ensure higher-tier items can still fill Lv.4/5 stalls if needed
        for (int i = 0; i < ENTRIES.size(); i++) {
            ExchangeEntry e = ENTRIES.get(i);
            if (e.category() != cat) continue;
            if (!tier1Local.contains(i) && !tier2Transit.contains(i) && !tier3Imported.contains(i)) {
                tier3Imported.add(i);
            }
        }

        java.util.Random rng = new java.util.Random(
                stallPos.asLong() * 6364136223846793005L ^ (currentDay * 0x9E3779B97F4A7C15L) ^ (cat.ordinal() * 7919L));
        java.util.Collections.shuffle(tier1Local, rng);
        java.util.Collections.shuffle(tier2Transit, rng);
        java.util.Collections.shuffle(tier3Imported, rng);

        int targetCount = Math.min(9, 4 + lvl); // Lv1=5, Lv2=6, Lv3=7, Lv4=8, Lv5=9
        List<Integer> picked = new ArrayList<>(targetCount);
        for (int idx : tier1Local) {
            if (picked.size() >= targetCount) break;
            picked.add(idx);
        }
        for (int idx : tier2Transit) {
            if (picked.size() >= targetCount) break;
            if (!picked.contains(idx)) picked.add(idx);
        }
        for (int idx : tier3Imported) {
            if (picked.size() >= targetCount) break;
            if (!picked.contains(idx)) picked.add(idx);
        }
        return picked;
    }

    /**
     * Computes the Doubloon buy cost for a stall batch based on regional origin:
     * - Local export: standard base export cost (cheapest!)
     * - Neutral transit stock: +1 Doubloon transit fee (still profitable in High-Demand regions)
     * - High-demand foreign import lot: priced above local sell value so players can buy items for use without flipping.
     */
    public static int getStallBuyPrice(ExchangeEntry entry, MaritimeTradeRegion stallRegion) {
        if (entry.exportRegion() == stallRegion) {
            return entry.buyCostDbl();
        }
        if (!entry.isHighDemandIn(stallRegion)) {
            return entry.buyCostDbl() + 1;
        }
        return Math.max(entry.buyCostDbl() + 2, entry.getRegionalSellBase(stallRegion) + 1);
    }

    /**
     * Rolls today's 5 rotating "Wanted Today" import requests for a Market Stall.
     * Index 0 is the Stall's Daily Spotlight (+15% bonus within balanced cap).
     */
    public static List<Integer> getDailyWantedIndices(
            BlockPos stallPos,
            StallCategory cat,
            MaritimeTradeRegion region,
            long currentDay
    ) {
        List<Integer> demanded = new ArrayList<>();
        for (int i = 0; i < ENTRIES.size(); i++) {
            ExchangeEntry e = ENTRIES.get(i);
            if (e.category() == cat && e.isHighDemandIn(region)) {
                demanded.add(i);
            }
        }
        java.util.Random rng = new java.util.Random(
                stallPos.asLong() * 2862933555777941757L ^ (currentDay * 0x517CC1B727220A95L) ^ (cat.ordinal() * 104729L));
        java.util.Collections.shuffle(demanded, rng);
        int count = Math.min(5, demanded.size());
        return new ArrayList<>(demanded.subList(0, count));
    }

    @Nullable
    public static ExchangeEntry findEntry(Item item) {
        for (ExchangeEntry e : ENTRIES) {
            if (e.item() == item) {
                return e;
            }
        }
        return null;
    }

    /** Stamps the purchase port's coordinates so long-haul maritime voyages earn distance bonuses. */
    public static void stampOrigin(ItemStack stack, BlockPos originPos, MaritimeTradeRegion originRegion) {
        if (stack.isEmpty() || originPos == null) return;
        CustomData existing = com.lexovian.currentsoftrade.compat.CustomData.getOrNull(stack);
        CompoundTag tag = existing != null ? existing.copyTag() : new CompoundTag();
        tag.putInt(TAG_ORIGIN_X, originPos.getX());
        tag.putInt(TAG_ORIGIN_Z, originPos.getZ());
        tag.putString(TAG_ORIGIN_REGION, originRegion.getId());
        com.lexovian.currentsoftrade.compat.CustomData.set(stack, CustomData.of(tag));
    }

    /** Returns true if this item was purchased at the same harbor (within 32 blocks), preventing same-port flip exploits. */
    public static boolean isSameOriginHarbor(ItemStack stack, BlockPos sellPos) {
        if (stack.isEmpty() || sellPos == null) return false;
        CustomData cd = com.lexovian.currentsoftrade.compat.CustomData.getOrNull(stack);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        if (!tag.contains(TAG_ORIGIN_X) || !tag.contains(TAG_ORIGIN_Z)) return false;
        double dx = sellPos.getX() - tag.getInt(TAG_ORIGIN_X);
        double dz = sellPos.getZ() - tag.getInt(TAG_ORIGIN_Z);
        return (dx * dx + dz * dz) <= (32.0D * 32.0D);
    }

    /** Returns Long-Haul Distance Bonus percentage: 0%, +10% (>=500m), +20% (>=1500m), +30% (>=3000m). */
    public static int computeDistanceBonusPercent(ItemStack stack, BlockPos sellPos) {
        if (stack.isEmpty() || sellPos == null) return 0;
        CustomData cd = com.lexovian.currentsoftrade.compat.CustomData.getOrNull(stack);
        if (cd == null) return 0;
        CompoundTag tag = cd.copyTag();
        if (!tag.contains(TAG_ORIGIN_X) || !tag.contains(TAG_ORIGIN_Z)) return 0;
        double dx = sellPos.getX() - tag.getInt(TAG_ORIGIN_X);
        double dz = sellPos.getZ() - tag.getInt(TAG_ORIGIN_Z);
        double dist = Math.hypot(dx, dz);
        if (dist >= 3000.0D) return 30;
        if (dist >= 1500.0D) return 20;
        if (dist >= 500.0D) return 10;
        return 0;
    }

    /** Estimates total Doubloon cargo value carried by a player + their ridden ship (used for Cargo Heat & Insurance). */
    public static int estimateCarriedCargoValue(ServerPlayer player) {
        int total = 0;
        total += estimateContainerValue(player.getInventory());
        if (player.getRootVehicle() instanceof SloopEntity sloop) {
            total += estimateContainerValue(sloop);
        } else if (player.getRootVehicle() instanceof TradeBoatEntity tb) {
            total += estimateContainerValue(tb);
        }
        return total;
    }

    public static int estimateContainerValue(Container container) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack st = container.getItem(i);
            if (st.isEmpty()) continue;
            ExchangeEntry e = findEntry(st.getItem());
            if (e != null) {
                total += (int) Math.round((st.getCount() / (double) Math.max(1, e.sellQty())) * e.baseSellDbl());
            }
        }
        return total;
    }

    /**
     * Cargo Heat bonus (0.0 to +0.25) added to Corsair spawn chance when sailing with valuable goods.
     */
    public static double computeCargoHeatBonus(ServerPlayer player) {
        int value = estimateCarriedCargoValue(player);
        if (value >= 120) return 0.25D;
        if (value >= 60) return 0.15D;
        if (value >= 25) return 0.08D;
        return 0.0D;
    }
}
