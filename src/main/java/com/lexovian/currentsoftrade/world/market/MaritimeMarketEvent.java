package com.lexovian.currentsoftrade.world.market;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * World-wide dynamic Maritime Market Events (Boom / Shortage) rotating every 3 Minecraft days.
 * Purely deterministic from Level#getDayTime() so client Atlas/Chart Table and server harbors
 * are always 100% synchronized without extra network packets.
 */
public enum MaritimeMarketEvent {
    CALM_SEAS("calm_seas", 0x90A4AE, 1.0D),
    SPICE_SHORTAGE("spice_shortage", 0xFF8A3D, 1.50D),
    SILK_PORCELAIN_BOOM("silk_porcelain_boom", 0xBA68C8, 1.45D),
    TEA_CACAO_CRAZE("tea_cacao_craze", 0x66BB6A, 1.50D),
    LIVESTOCK_FESTIVAL("livestock_festival", 0xFFD54F, 1.40D),
    WHOLESALE_SURGE("wholesale_surge", 0x4FC3F7, 1.35D);

    public static final long CYCLE_TICKS = 24000L * 3L; // 3 Minecraft days per market bulletin

    private final String id;
    private final int color;
    private final double multiplier;

    MaritimeMarketEvent(String id, int color, double multiplier) {
        this.id = id;
        this.color = color;
        this.multiplier = multiplier;
    }

    public String getId() {
        return this.id;
    }

    public int getColor() {
        return this.color;
    }

    public double getMultiplier() {
        return this.multiplier;
    }

    public int getBonusPercent() {
        return (int) Math.round((this.multiplier - 1.0D) * 100.0D);
    }

    public Component getDisplayName() {
        return Component.translatable("market.currents_of_trade." + this.id + ".name");
    }

    public Component getDescription() {
        return Component.translatable("market.currents_of_trade." + this.id + ".desc");
    }

    public static MaritimeMarketEvent getCurrent(@Nullable Level level) {
        if (level == null) return CALM_SEAS;
        long cycle = Math.floorDiv(level.getOverworldClockTime(), CYCLE_TICKS);
        MaritimeMarketEvent[] values = values();
        int idx = (int) Math.floorMod(cycle * 5L + 1L, values.length);
        return values[idx];
    }

    public static int getDaysRemaining(@Nullable Level level) {
        if (level == null) return 3;
        long remTicks = CYCLE_TICKS - Math.floorMod(level.getOverworldClockTime(), CYCLE_TICKS);
        return Math.max(1, (int) Math.ceil(remTicks / 24000.0D));
    }

    /**
     * Returns true if this market event boosts the Doubloon payout of delivering {@code deliveredCostA}
     * to a harbor in {@code targetRegion}.
     */
    public boolean appliesTo(ItemStack deliveredCostA, @Nullable MaritimeTradeRegion targetRegion) {
        if (this == CALM_SEAS || deliveredCostA.isEmpty()) return false;
        return switch (this) {
            case SPICE_SHORTAGE -> (targetRegion == null || targetRegion == MaritimeTradeRegion.COLD || targetRegion == MaritimeTradeRegion.TEMPERATE)
                    && (deliveredCostA.is(CurrentsofTrade.SPICE_SACK.get())
                    || deliveredCostA.is(CurrentsofTrade.CINNAMON_QUILLS.get())
                    || deliveredCostA.is(CurrentsofTrade.SAFFRON_BUNDLE.get())
                    || deliveredCostA.is(CurrentsofTrade.SPICE_CRATE.get())
                    || deliveredCostA.is(CurrentsofTrade.MYRRH_RESIN.get())
                    || deliveredCostA.is(CurrentsofTrade.CLOVE_JAR.get())
                    || deliveredCostA.is(CurrentsofTrade.AMBERGRIS_CHUNK.get()));
            case SILK_PORCELAIN_BOOM -> (targetRegion == null || targetRegion == MaritimeTradeRegion.ARID || targetRegion == MaritimeTradeRegion.TROPICAL)
                    && (deliveredCostA.is(CurrentsofTrade.SILK_BALE.get())
                    || deliveredCostA.is(CurrentsofTrade.FINE_PORCELAIN.get())
                    || deliveredCostA.is(CurrentsofTrade.VELVET_BOLT.get())
                    || deliveredCostA.is(CurrentsofTrade.TYRIAN_PURPLE.get())
                    || deliveredCostA.is(CurrentsofTrade.VENETIAN_GLASS.get())
                    || deliveredCostA.is(CurrentsofTrade.SCRIMSHAW_CARVING.get())
                    || deliveredCostA.is(CurrentsofTrade.LAPIS_SCARAB.get())
                    || deliveredCostA.is(CurrentsofTrade.EBONY_CARVING.get())
                    || deliveredCostA.is(CurrentsofTrade.SILVER_GOBLET.get())
                    || deliveredCostA.is(CurrentsofTrade.RED_CORAL_BRANCH.get())
                    || deliveredCostA.is(CurrentsofTrade.TURQUOISE_AMULET.get())
                    || deliveredCostA.is(CurrentsofTrade.MALACHITE_BOX.get()));
            case TEA_CACAO_CRAZE -> (targetRegion == null || targetRegion == MaritimeTradeRegion.COLD || targetRegion == MaritimeTradeRegion.TEMPERATE)
                    && (deliveredCostA.is(CurrentsofTrade.TEA_BRICK.get())
                    || deliveredCostA.is(CurrentsofTrade.VANILLA_BUNDLE.get())
                    || deliveredCostA.is(CurrentsofTrade.CACAO_ELIXIR.get())
                    || deliveredCostA.is(CurrentsofTrade.COCOA_CRATE.get()));
            case LIVESTOCK_FESTIVAL -> deliveredCostA.is(CurrentsofTrade.ANIMAL_CAGE.get());
            case WHOLESALE_SURGE -> deliveredCostA.getItem() instanceof com.lexovian.currentsoftrade.item.TradeCrateItem;
            default -> false;
        };
    }

    /**
     * Applies any active market event payout multiplier to a Doubloon reward stack.
     */
    public ItemStack applyPayoutBonus(ItemStack deliveredCostA, ItemStack baseReward, @Nullable MaritimeTradeRegion targetRegion) {
        if (baseReward.isEmpty() || !baseReward.is(CurrentsofTrade.DOUBLOON.get())) {
            return baseReward;
        }
        if (!appliesTo(deliveredCostA, targetRegion)) {
            return baseReward;
        }
        int boosted = Math.min(baseReward.getMaxStackSize(), Math.max(baseReward.getCount() + 1, (int) Math.round(baseReward.getCount() * this.multiplier)));
        ItemStack copy = baseReward.copy();
        copy.setCount(boosted);
        return copy;
    }
}
