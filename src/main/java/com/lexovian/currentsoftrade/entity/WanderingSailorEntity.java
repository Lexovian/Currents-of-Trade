package com.lexovian.currentsoftrade.entity;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class WanderingSailorEntity extends WanderingTrader {

    public static final int LEAGUE_COUNT = 12;
    private static final EntityDataAccessor<Integer> DATA_TRADE_LEAGUE =
            SynchedEntityData.defineId(WanderingSailorEntity.class, EntityDataSerializers.INT);

    // Stay time: min 7 minutes (8,400 ticks), max 15 minutes (18,000 ticks)
    public static final int MIN_DESPAWN_DELAY = 8400;
    public static final int MAX_DESPAWN_DELAY = 18000;
    public static final int DEFAULT_DESPAWN_DELAY = 12000; // ~10 minutes
    private int sailorDespawnDelay = DEFAULT_DESPAWN_DELAY;

    @Nullable
    private java.util.UUID mooredBoatUUID = null;

    public @Nullable java.util.UUID getMooredBoatUUID() {
        return this.mooredBoatUUID;
    }

    public void setMooredBoatUUID(@Nullable java.util.UUID uuid) {
        this.mooredBoatUUID = uuid;
    }

    public int getTradeLeague() {
        return Mth.clamp(this.entityData.get(DATA_TRADE_LEAGUE), 0, LEAGUE_COUNT - 1);
    }

    public void setTradeLeague(int leagueId) {
        int clamped = Mth.clamp(leagueId, 0, LEAGUE_COUNT - 1);
        this.entityData.set(DATA_TRADE_LEAGUE, clamped);
        this.setCustomName(Component.translatable("entity.currents_of_trade.wandering_sailor.league_" + clamped));
        if (!this.level().isClientSide()) {
            if (this.level() instanceof ServerLevel _wsSl) this.updateTrades(_wsSl);
        }
    }

    public WanderingSailorEntity(EntityType<? extends WanderingTrader> entityType, Level level) {
        super(entityType, level);
        int initLeague = level != null ? level.getRandom().nextInt(LEAGUE_COUNT) : 0;
        this.entityData.set(DATA_TRADE_LEAGUE, initLeague);
        this.setCustomName(Component.translatable("entity.currents_of_trade.wandering_sailor.league_" + initLeague));
        this.setCustomNameVisible(true);
        if (level != null && !level.isClientSide()) {
            this.sailorDespawnDelay = level.getRandom().nextIntBetweenInclusive(MIN_DESPAWN_DELAY, MAX_DESPAWN_DELAY);
            this.setDespawnDelay(this.sailorDespawnDelay);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TRADE_LEAGUE, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 26.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.5D);
    }

    @Override
    protected void updateTrades(ServerLevel level) {
        MerchantOffers offers = this.getOffers();
        offers.clear();

        long baseSeed = this.getUUID().getLeastSignificantBits() ^ ((long) this.getId() * 0x9E3779B97F4A7C15L);

        // ── Fixed trades: currency swap (xp=0) + Wandering Sailor's exclusive caged livestock ──
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 2),                  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 1), 12, 0, 0.0F));
        offers.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(Items.EMERALD, 2),                  12, 0, 0.0F));

        ItemStack primaryCage = com.lexovian.currentsoftrade.item.AnimalCageItem.createDeterministicCage(baseSeed ^ 7919L);
        offers.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), primaryCage, 2, 12, 0.05F));

        // ── Pool A & B: Visiting Maritime Trade League Cargo (5 Signature Imports + 3 Foreign Buybacks) ──
        // Every one of the 12 Leagues carries 9 themed trade goods/crates (priced >= home stall export cost)
        // and 6 foreign demand buybacks so every visiting flagship feels like a rich ocean caravan.
        List<MerchantOffer> leagueImports = new ArrayList<>();
        List<MerchantOffer> leagueBuybacks = new ArrayList<>();

        switch (this.getTradeLeague()) {
            case 0 -> { // Golden Levant Company (Arid spices, silk, crates & desert relics; buys Cold/Temperate goods)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SAFFRON_BUNDLE.get(), 2),     5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1),          4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.FRANKINCENSE_TEARS.get(), 2), 5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.MYRRH_RESIN.get(), 2),        5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.LAPIS_SCARAB.get(), 1),       4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TURQUOISE_AMULET.get(), 1),   4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.INDIGO_DYE_CAKE.get(), 2),    4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.SPICE_CRATE.get(), 1),        3, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SALT_CRATE.get(), 1),         4, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FISH_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.WOOL_BALE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.ERMINE_PELT.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.AMBER_VIAL.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.TEA_BRICK.get(), 2),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FINE_PORCELAIN.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
            }
            case 1 -> { // Boreal Amber Hanse (Arctic amber, pelts, fish & ivory; buys Arid/Tropical goods)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.AMBER_VIAL.get(), 1),        5, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.NARWHAL_IVORY.get(), 1),     3, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.ERMINE_PELT.get(), 1),       4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SCRIMSHAW_CARVING.get(), 1), 4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.AMBERGRIS_CHUNK.get(), 1),   4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.MALACHITE_BOX.get(), 1),     4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.FISH_CRATE.get(), 1),        4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.AMMONITE_FOSSIL.get(), 1),   4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.WOOL_BALE.get(), 1),         4, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SALT_CRATE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.COCOA_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SAFFRON_BUNDLE.get(), 2),  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.CACAO_ELIXIR.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SILK_BALE.get(), 1),       new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.CINNAMON_QUILLS.get(), 2), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
            }
            case 2 -> { // Emerald Archipelago Guild (Tropical spices, resins, coral & carvings; buys Cold/Temperate/Arid goods)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SANDALWOOD.get(), 2),          5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.CACAO_ELIXIR.get(), 1),        4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get(), 1), 4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CINNAMON_QUILLS.get(), 2),     5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CLOVE_JAR.get(), 2),           5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.EBONY_CARVING.get(), 1),       4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.COCOA_CRATE.get(), 1),         4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.VANILLA_BUNDLE.get(), 3),      5, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1),    4, 12, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FISH_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SALT_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.VENETIAN_GLASS.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FINE_PORCELAIN.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.WOOL_BALE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.VELVET_BOLT.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
            }
            case 3 -> { // Imperial Jade Flotilla (Porcelain, jade, silk, tea & royal silver; buys Spices & Rare Relics)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.FINE_PORCELAIN.get(), 1), 4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.JADE_FIGURINE.get(), 1),  3, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VELVET_BOLT.get(), 1),    4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VENETIAN_GLASS.get(), 1), 4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILVER_GOBLET.get(), 1),  4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.TEA_BRICK.get(), 2),      5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1),      4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TYRIAN_PURPLE.get(), 1),  4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.LUMINOUS_PEARL.get(), 1), 2, 18, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SPICE_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 9), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SUGAR_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.AMBERGRIS_CHUNK.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DAMASCUS_STEEL.get(), 1),  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 7), 3, 16, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.ERMINE_PELT.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SANDALWOOD.get(), 2),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
            }
            case 4 -> { // Crimson Privateer Syndicate (Contraband exotics, arms, repair, salvage; buys Plunder & Cargo)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.DAMASCUS_STEEL.get(), 1),      4, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.MESSAGE_IN_A_BOTTLE.get(), 1), 5, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CANNONBALL_ITEM.get(), 6),     6, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 2),     4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.CAPTAINS_PIPE.get(), 1),       2, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SALVAGE_DREDGE.get(), 1),      2, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1),           3, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get(), 1), 4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.MALACHITE_BOX.get(), 1),       3, 14, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.AMBER_VIAL.get(), 1),       new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SILVER_GOBLET.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 3, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(Items.COOKED_SALMON, 12),                   new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), 6, 6,  0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.TURQUOISE_AMULET.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SPICE_CRATE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 9), 3, 14, 0.05F));
            }
            case 5 -> { // Azure Thalassocracy (Deep-sea instruments, dyes & reef relics; buys Ocean Salvage & Goods)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.BRASS_ASTROLABE.get(), 1),   3, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.STORM_GLASS.get(), 1),       3, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TYRIAN_PURPLE.get(), 1),     4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1),  4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.LUMINOUS_PEARL.get(), 1),    3, 18, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.AMMONITE_FOSSIL.get(), 1),   4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.AMBERGRIS_CHUNK.get(), 1),   4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SCRIMSHAW_CARVING.get(), 1), 4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VENETIAN_GLASS.get(), 1),    4, 14, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(Items.NAUTILUS_SHELL, 1),                      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(Items.PRISMARINE_CRYSTALS, 12),                new ItemStack(CurrentsofTrade.DOUBLOON.get(), 2), 5, 8,  0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.AMMONITE_FOSSIL.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 3, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.MESSAGE_IN_A_BOTTLE.get(), 2), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), 4, 8,  0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SALT_CRATE.get(), 1),          new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.JADE_FIGURINE.get(), 1),       new ItemStack(CurrentsofTrade.DOUBLOON.get(), 7), 3, 16, 0.05F));
            }
            case 6 -> { // Tyrian Merchant Republic (Royal dyes, glass, velvet, silk & silverware; buys Wool, Salt & Relics)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TYRIAN_PURPLE.get(), 1),      4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VENETIAN_GLASS.get(), 1),     4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VELVET_BOLT.get(), 1),        4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILVER_GOBLET.get(), 1),      4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.INDIGO_DYE_CAKE.get(), 2),    5, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1),          4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.FINE_PORCELAIN.get(), 1),     4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.FRANKINCENSE_TEARS.get(), 2), 5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SAFFRON_BUNDLE.get(), 2),     4, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.WOOL_BALE.get(), 1),        new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SALT_CRATE.get(), 1),       new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 3, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.LAPIS_SCARAB.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.EBONY_CARVING.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.NARWHAL_IVORY.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 7), 3, 16, 0.05F));
            }
            case 7 -> { // Ivory Coast Chartered Fleet (Ebony, bullion, cocoa, vanilla & desert gems; buys Sugar, Spices & Porcelain)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.EBONY_CARVING.get(), 1),      4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.COIN_BUNDLE.get(), 1),        4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.COCOA_CRATE.get(), 1),        4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.VANILLA_BUNDLE.get(), 3),     5, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SAFFRON_BUNDLE.get(), 2),     4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TURQUOISE_AMULET.get(), 1),   4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.LAPIS_SCARAB.get(), 1),       4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.CACAO_ELIXIR.get(), 1),       4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SANDALWOOD.get(), 2),         4, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SUGAR_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SPICE_SACK.get(), 4),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), 4, 8,  0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FINE_PORCELAIN.get(), 1),  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.BRASS_ASTROLABE.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.VELVET_BOLT.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.AMBER_VIAL.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 12, 0.05F));
            }
            case 8 -> { // Sunda Spice Armada (Bulk spice crates, cloves, cinnamon, sandalwood & aromatics; buys Fish, Silk & Silver)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.SPICE_CRATE.get(), 1),         4, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CLOVE_JAR.get(), 2),           5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CINNAMON_QUILLS.get(), 2),     5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SANDALWOOD.get(), 2),          5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get(), 1), 4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.TEA_BRICK.get(), 2),           5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.SPICE_SACK.get(), 3),          5, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SUGAR_CRATE.get(), 1),         4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.MYRRH_RESIN.get(), 2),         4, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FISH_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SILK_BALE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SILVER_GOBLET.get(), 1),  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.MALACHITE_BOX.get(), 1),  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.VENETIAN_GLASS.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.WOOL_BALE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
            }
            case 9 -> { // Sunstone Reef Syndicate (Coral divers, pearls, sponges, fossils & tropical elixirs; buys Repairs & Resins)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1),  5, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.LUMINOUS_PEARL.get(), 1),    3, 18, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.AMMONITE_FOSSIL.get(), 1),   4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(Items.SEA_LANTERN, 6),                       4, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(Items.SPONGE, 2),                            3, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.CACAO_ELIXIR.get(), 1),      4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.TURQUOISE_AMULET.get(), 1),  4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.JADE_FIGURINE.get(), 1),     3, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SALT_CRATE.get(), 1),        4, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 3), 4, 8,  0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.TRAWL_NET.get(), 1),          new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 2, 12, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.FRANKINCENSE_TEARS.get(), 2), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.MYRRH_RESIN.get(), 2),        new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.ERMINE_PELT.get(), 1),        new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.WOOL_BALE.get(), 1),          new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
            }
            case 10 -> { // Ironfjord Whalers' Union (Bulk fish, ambergris, scrimshaw, ivory, pelts & harpoons; buys Tropical Cargo)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.FISH_CRATE.get(), 1),        5, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.AMBERGRIS_CHUNK.get(), 1),   4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SCRIMSHAW_CARVING.get(), 1), 4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.NARWHAL_IVORY.get(), 1),     3, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 8), new ItemStack(CurrentsofTrade.SWIVEL_HARPOON.get(), 1),    2, 18, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6), new ItemStack(CurrentsofTrade.TRAWL_NET.get(), 1),         2, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.ERMINE_PELT.get(), 1),       4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.AMBER_VIAL.get(), 1),        4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.MALACHITE_BOX.get(), 1),     4, 14, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.COCOA_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SUGAR_CRATE.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.CINNAMON_QUILLS.get(), 2), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.CLOVE_JAR.get(), 2),       new ItemStack(CurrentsofTrade.DOUBLOON.get(), 4), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SALT_CRATE.get(), 1),      new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 10, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SAFFRON_BUNDLE.get(), 2),  new ItemStack(CurrentsofTrade.DOUBLOON.get(), 5), 4, 12, 0.05F));
            }
            default -> { // 11: Alabaster Cartographic Society (Charts, journals, instruments & scholar exotics; buys Relics)
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.NAUTICAL_CHART.get(), 1),      4, 8,  0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.ROUTE_JOURNAL.get(), 1),       3, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.CAPTAINS_SPYGLASS.get(), 1),   2, 16, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.BRASS_ASTROLABE.get(), 1),     3, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.STORM_GLASS.get(), 1),         3, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.MESSAGE_IN_A_BOTTLE.get(), 2), 4, 10, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.AMMONITE_FOSSIL.get(), 1),     4, 12, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VENETIAN_GLASS.get(), 1),      4, 14, 0.05F));
                leagueImports.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.TEA_BRICK.get(), 2),           5, 10, 0.05F));

                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.LAPIS_SCARAB.get(), 1),     new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.TURQUOISE_AMULET.get(), 1), new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.JADE_FIGURINE.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 7), 3, 16, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.EBONY_CARVING.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.MALACHITE_BOX.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
                leagueBuybacks.add(new MerchantOffer(new ItemCost(CurrentsofTrade.SILVER_GOBLET.get(), 1),    new ItemStack(CurrentsofTrade.DOUBLOON.get(), 6), 3, 14, 0.05F));
            }
        }

        // ── Pool C: Cross-Sea Trade Goods & Bulk Cargo Crates (picks 3 extra trade items!) ──
        // Ensures every visiting flagship always brings a rich variety of actual regional trade goods & crates.
        List<MerchantOffer> crossSeaGoods = new ArrayList<>();
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.FISH_CRATE.get(), 1),          4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SALT_CRATE.get(), 1),          4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.COCOA_CRATE.get(), 1),         4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SUGAR_CRATE.get(), 1),         4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.WOOL_BALE.get(), 1),           4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7), new ItemStack(CurrentsofTrade.SPICE_CRATE.get(), 1),         3, 14, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.SALT_POUCH.get(), 4),          5, 6,  0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.SPICE_SACK.get(), 3),          5, 8,  0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(CurrentsofTrade.VANILLA_BUNDLE.get(), 3),      5, 8,  0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.TEA_BRICK.get(), 2),           5, 8,  0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.FRANKINCENSE_TEARS.get(), 2),  4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CINNAMON_QUILLS.get(), 2),     4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.CLOVE_JAR.get(), 2),           4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(CurrentsofTrade.SANDALWOOD.get(), 2),          4, 10, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.SAFFRON_BUNDLE.get(), 2),      4, 12, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.INDIGO_DYE_CAKE.get(), 2),     4, 12, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.MYRRH_RESIN.get(), 2),         4, 12, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4), new ItemStack(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1),    4, 12, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1),           3, 14, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.FINE_PORCELAIN.get(), 1),      3, 14, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.ERMINE_PELT.get(), 1),         3, 14, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.VELVET_BOLT.get(), 1),         3, 14, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.LAPIS_SCARAB.get(), 1),        3, 14, 0.05F));
        crossSeaGoods.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5), new ItemStack(CurrentsofTrade.SILVER_GOBLET.get(), 1),       3, 14, 0.05F));

        // ── Pool D: Ocean Provisions & Hard-to-Find Maritime Materials (picks 2) ──
        List<MerchantOffer> oceanProvisions = new ArrayList<>();
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3), new ItemStack(Items.SPONGE, 1),           4, 8, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.SEA_LANTERN, 4),      4, 6, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.PRISMARINE_SHARD, 8), 6, 5, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.GLOW_INK_SAC, 6),     6, 5, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.BLUE_ICE, 4),         6, 5, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.SEA_PICKLE, 6),       6, 4, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.NAUTILUS_SHELL, 1),   3, 8, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.NAME_TAG, 1),         3, 8, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(Items.LEAD, 2),             4, 5, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(Items.COOKED_SALMON, 4),    6, 2, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(Items.TUBE_CORAL_BLOCK, 4), 6, 4, 0.05F));
        oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 1), new ItemStack(Items.FIRE_CORAL_BLOCK, 4), 6, 4, 0.05F));

        // Optional Farmer's Delight soft-compat maritime provisions (zero hard dependency)
        for (String fdId : new String[]{"fish_stew", "grilled_salmon", "squid_ink_pasta"}) {
            net.minecraft.resources.Identifier rl = net.minecraft.resources.Identifier.fromNamespaceAndPath("farmersdelight", fdId);
            if (net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(rl)) {
                net.minecraft.world.item.Item fdItem = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(rl);
                if (fdItem != Items.AIR) {
                    oceanProvisions.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 2), new ItemStack(fdItem, 2), 6, 4, 0.05F));
                }
            }
        }

        // ── Pool E: Rare Sea Curios, Figureheads, Maritime Enchanted Books & Fleet Charters (picks 3) ──
        List<MerchantOffer> seaCurios = new ArrayList<>();
        ItemStack secondaryCage = com.lexovian.currentsoftrade.item.AnimalCageItem.createDeterministicCage(baseSeed ^ 104729L);
        EntityType<?> primaryType = com.lexovian.currentsoftrade.item.AnimalCageItem.getStoredAnimalType(primaryCage);
        for (int attempt = 1; attempt <= 12 && primaryType != null && primaryType == com.lexovian.currentsoftrade.item.AnimalCageItem.getStoredAnimalType(secondaryCage); attempt++) {
            secondaryCage = com.lexovian.currentsoftrade.item.AnimalCageItem.createDeterministicCage((baseSeed ^ 104729L) + attempt * 997L);
        }
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6),  secondaryCage, 2, 14, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 3),  new ItemStack(CurrentsofTrade.MESSAGE_IN_A_BOTTLE.get(), 1), 4, 10, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6),  new ItemStack(CurrentsofTrade.CAPTAINS_PIPE.get(), 1),       2, 18, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 4),  new ItemStack(CurrentsofTrade.TRADE_CHARTER.get(), 1),       3, 12, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 5),  new ItemStack(CurrentsofTrade.AMMONITE_FOSSIL.get(), 1),     2, 15, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 6),  new ItemStack(CurrentsofTrade.JADE_FIGURINE.get(), 1),       2, 18, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 7),  new ItemStack(CurrentsofTrade.NARWHAL_IVORY.get(), 1),       2, 18, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 9),  Optional.of(new ItemCost(Items.EMERALD, 3)), new ItemStack(CurrentsofTrade.LUMINOUS_PEARL.get(), 1), 2, 22, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 16), Optional.of(new ItemCost(Items.EMERALD, 6)), new ItemStack(Items.HEART_OF_THE_SEA, 1),                 1, 30, 0.05F));
        seaCurios.add(new MerchantOffer(new ItemCost(CurrentsofTrade.DOUBLOON.get(), 42), Optional.of(new ItemCost(Items.EMERALD, 8)), new ItemStack(CurrentsofTrade.BRIG_ITEM.get(), 1),        1, 30, 0.05F));

        // Maritime-themed Enchanted Books (at most 1 rolled per sailor thanks to conflictsWithExisting)
        addEnchantedBookOffer(seaCurios, Enchantments.DEPTH_STRIDER,   3, 8);
        addEnchantedBookOffer(seaCurios, Enchantments.RESPIRATION,     3, 8);
        addEnchantedBookOffer(seaCurios, Enchantments.LUCK_OF_THE_SEA, 3, 7);
        addEnchantedBookOffer(seaCurios, Enchantments.LURE,            3, 7);
        addEnchantedBookOffer(seaCurios, Enchantments.RIPTIDE,         3, 10);

        // ── Deterministic shuffle per sailor entity ──
        java.util.Random rng = new java.util.Random(baseSeed ^ 2654435761L);
        Collections.shuffle(leagueImports, rng);
        rng.setSeed(baseSeed ^ 1597334677L);
        Collections.shuffle(crossSeaGoods, rng);
        rng.setSeed(baseSeed ^ 2246822519L);
        Collections.shuffle(leagueBuybacks, rng);
        rng.setSeed(baseSeed ^ 3266489917L);
        Collections.shuffle(oceanProvisions, rng);
        rng.setSeed(baseSeed ^ 668265263L);
        Collections.shuffle(seaCurios, rng);

        // Rich 19-offer merchant roster: 2 swaps + 1 cage + 5 league cargo + 3 cross-sea goods + 3 league buybacks + 2 provisions + 3 rare curios
        addFilteredFromPool(offers, leagueImports, 5);
        addFilteredFromPool(offers, crossSeaGoods, 3);
        addFilteredFromPool(offers, leagueBuybacks, 3);
        addFilteredFromPool(offers, oceanProvisions, 2);
        addFilteredFromPool(offers, seaCurios, 3);
    }

    private void addEnchantedBookOffer(List<MerchantOffer> pool, ResourceKey<Enchantment> enchKey, int enchLevel, int doubloonCost) {
        if (this.level() == null) return;
        var registryOpt = this.level().registryAccess().lookup(Registries.ENCHANTMENT);
        if (registryOpt.isEmpty()) return;
        var holderOpt = registryOpt.get().get(enchKey);
        if (holderOpt.isEmpty()) return;
        ItemStack book = net.minecraft.world.item.enchantment.EnchantmentHelper.createBook(new EnchantmentInstance(holderOpt.get(), enchLevel));
        pool.add(new MerchantOffer(
                new ItemCost(CurrentsofTrade.DOUBLOON.get(), doubloonCost),
                Optional.of(new ItemCost(Items.BOOK, 1)),
                book,
                1,
                20,
                0.05F
        ));
    }

    private static void addFilteredFromPool(MerchantOffers offers, List<MerchantOffer> pool, int limit) {
        int added = 0;
        for (MerchantOffer cand : pool) {
            if (added >= limit) break;
            if (!conflictsWithExisting(offers, cand)) {
                offers.add(cand);
                added++;
            }
        }
    }

    private static boolean conflictsWithExisting(MerchantOffers offers, MerchantOffer cand) {
        ItemStack candA = cand.getBaseCostA();
        ItemStack candRes = cand.getResult();
        boolean candSellsItem = candA.is(CurrentsofTrade.DOUBLOON.get()) || candA.is(Items.EMERALD);
        boolean candBuysItem = candRes.is(CurrentsofTrade.DOUBLOON.get()) || candRes.is(Items.EMERALD);

        for (MerchantOffer ex : offers) {
            ItemStack exA = ex.getBaseCostA();
            ItemStack exRes = ex.getResult();
            boolean exIsCurrencySwap = (exA.is(Items.EMERALD) && exRes.is(CurrentsofTrade.DOUBLOON.get()))
                    || (exA.is(CurrentsofTrade.DOUBLOON.get()) && exRes.is(Items.EMERALD));
            if (exIsCurrencySwap) continue;

            // Block duplicate sales of the same item (allow a second Animal Cage ONLY if it holds a different species)
            if (candSellsItem && ItemStack.isSameItem(exRes, candRes)) {
                if (candRes.getItem() instanceof com.lexovian.currentsoftrade.item.AnimalCageItem) {
                    EntityType<?> exAnimal = com.lexovian.currentsoftrade.item.AnimalCageItem.getStoredAnimalType(exRes);
                    EntityType<?> candAnimal = com.lexovian.currentsoftrade.item.AnimalCageItem.getStoredAnimalType(candRes);
                    if (exAnimal != null && exAnimal == candAnimal) return true;
                } else {
                    return true;
                }
            }
            // Block duplicate buybacks of the same item
            if (candBuysItem && ItemStack.isSameItem(exA, candA)) {
                return true;
            }
            // Block inverse buy/sell arbitrage loop on the same sailor
            if (candSellsItem && ItemStack.isSameItem(exA, candRes)) return true;
            if (candBuysItem && ItemStack.isSameItem(exRes, candA)) return true;
        }
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        if (itemstack.is(Items.NAME_TAG)) {
            itemstack.interactLivingEntity(player, this, hand);
            return InteractionResult.SUCCESS;
        }
        if (this.isAlive() && !this.isTrading() && !this.isBaby()) {
            if (hand == InteractionHand.MAIN_HAND) {
                this.setTradingPlayer(player);
                this.openTradingScreen(player, this.getDisplayName(), 1);
            }
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide()) {
            if (--this.sailorDespawnDelay <= 0) {
                // Despawn gracefully with smoke particles
                if (this.getVehicle() != null) {
                    var vehicle = this.getVehicle();
                    this.stopRiding();
                    vehicle.discard();
                }
                if (this.mooredBoatUUID != null && this.level() instanceof ServerLevel serverLevel) {
                    net.minecraft.world.entity.Entity boat = serverLevel.getEntity(this.mooredBoatUUID);
                    if (boat != null && boat.isAlive()) {
                        serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                                boat.getX(), boat.getY() + 0.5, boat.getZ(),
                                15, 0.4, 0.4, 0.4, 0.02);
                        boat.discard();
                    }
                }
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                            this.getX(), this.getY() + 1.0, this.getZ(),
                            20, 0.5, 0.5, 0.5, 0.02);
                }
                this.discard();
            }
        }
    }

    @Override
    public void die(DamageSource damageSource) {
        super.die(damageSource);
        if (!this.level().isClientSide() && this.mooredBoatUUID != null && this.level() instanceof ServerLevel serverLevel) {
            net.minecraft.world.entity.Entity boat = serverLevel.getEntity(this.mooredBoatUUID);
            if (boat != null && boat.isAlive()) {
                serverLevel.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        boat.getX(), boat.getY() + 0.5, boat.getZ(),
                        15, 0.4, 0.4, 0.4, 0.02);
                boat.discard();
            }
        }
    }

    public int getSailorDespawnDelay() {
        return this.sailorDespawnDelay;
    }

    public void setSailorDespawnDelay(int delay) {
        this.sailorDespawnDelay = delay;
    }

    @Override
    public void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("SailorDespawnDelay", this.sailorDespawnDelay);
        output.putInt("TradeLeague", this.getTradeLeague());
        if (this.mooredBoatUUID != null) {
            output.store("MooredBoatUUID", UUIDUtil.CODEC, this.mooredBoatUUID);
        }
    }

    @Override
    public void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.sailorDespawnDelay = input.getIntOr("SailorDespawnDelay", this.sailorDespawnDelay);
        input.getInt("TradeLeague").ifPresent(league -> this.entityData.set(DATA_TRADE_LEAGUE, Mth.clamp(league, 0, LEAGUE_COUNT - 1)));
        this.mooredBoatUUID = input.read("MooredBoatUUID", UUIDUtil.CODEC).orElse(this.mooredBoatUUID);
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return this.isTrading() ? SoundEvents.WANDERING_TRADER_TRADE : SoundEvents.WANDERING_TRADER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource damageSource) {
        return SoundEvents.WANDERING_TRADER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.WANDERING_TRADER_DEATH;
    }
}
