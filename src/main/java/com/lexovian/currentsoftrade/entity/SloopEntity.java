package com.lexovian.currentsoftrade.entity;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Player-drivable sailing ship with custom 3D model, quarterdeck helm seating,
 * 18-slot Captain's Hold, and modular vessel customization (dyed sails, banner heraldry,
 * bow lantern, and copper-sheathed hull).
 */
public class SloopEntity extends Boat implements HasCustomInventoryScreen, ContainerEntity {

    public static final int SLOOP_CARGO_SLOTS = 18;

    // --- Multi-Part Hull Hitboxes ---
    public final ShipPart<SloopEntity> sternPart;
    public final ShipPart<SloopEntity> prowPart;
    private final ShipPart<?>[] subEntities;

    // --- Captain's Hold Inventory ---
    private NonNullList<ItemStack> itemStacks;
    @Nullable
    private ResourceKey<LootTable> lootTable;
    private long lootTableSeed;

    @SuppressWarnings("unchecked")
    public SloopEntity(EntityType<? extends Boat> entityType, Level level) {
        super(entityType, level);
        this.itemStacks = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        ShipPart<SloopEntity>[] parts = ShipPart.createShipDeckParts(this);
        this.sternPart = parts[0];
        this.prowPart = parts[3];
        this.subEntities = parts;
    }

    public SloopEntity(Level level, double x, double y, double z) {
        this(CurrentsofTrade.SLOOP.get(), level, x, y, z);
    }

    @SuppressWarnings("unchecked")
    protected SloopEntity(EntityType<? extends Boat> entityType, Level level, double x, double y, double z) {
        super(entityType, level);
        this.itemStacks = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        ShipPart<SloopEntity>[] parts = ShipPart.createShipDeckParts(this);
        this.sternPart = parts[0];
        this.prowPart = parts[3];
        this.subEntities = parts;
        ShipPart.updateShipDeckParts(this, this.subEntities);
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        for (int i = 0; i < this.subEntities.length; ++i) {
            this.subEntities[i].setId(id + i + 1);
        }
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.subEntities;
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!this.level().isClientSide && reason.shouldDestroy() && !this.isMerchantShip() && !this.isCorsairShip()) {
            Containers.dropContents(this.level(), this, this);
        }
        super.remove(reason);
        for (var part : this.subEntities) {
            part.remove(reason);
        }
    }

    @Override
    protected AABB makeBoundingBox() {
        double half = 0.68;
        return new AABB(
                this.getX() - half, this.getY(), this.getZ() - half,
                this.getX() + half, this.getY() + 0.85, this.getZ() + half
        );
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // Broad culling box matching the grand 2.4x scale model (16m mast height, 14m length, 10m beam)
        return new AABB(
                this.getX() - 10.0, this.getY() - 3.0, this.getZ() - 10.0,
                this.getX() + 10.0, this.getY() + 20.0, this.getZ() + 10.0
        );
    }

    // --- Synched Customization & State Data ---

    private static final EntityDataAccessor<Boolean> IS_MERCHANT_SHIP =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SAIL_COLOR =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> BANNER_STACK =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> BOW_LANTERN_TYPE =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> COPPER_HULL =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_SWIVEL_HARPOON =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_TRAWL_NET =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> FIGUREHEAD_TYPE =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SYNCED_CARGO_STACKS =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> IS_CORSAIR_SHIP =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<java.util.Optional<BlockPos>> MOORED_POS =
            SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);

    public boolean isMerchantShip() {
        return this.entityData.get(IS_MERCHANT_SHIP);
    }

    public void setMerchantShip(boolean merchantShip) {
        this.entityData.set(IS_MERCHANT_SHIP, merchantShip);
    }

    public int getSailColor() {
        return this.entityData.get(SAIL_COLOR);
    }

    public void setSailColor(int colorId) {
        this.entityData.set(SAIL_COLOR, colorId);
    }

    public ItemStack getBannerStack() {
        return this.entityData.get(BANNER_STACK);
    }

    public void setBannerStack(ItemStack stack) {
        this.entityData.set(BANNER_STACK, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    /** 0 = none, 1 = Lantern, 2 = Soul Lantern */
    public int getBowLanternType() {
        return this.entityData.get(BOW_LANTERN_TYPE);
    }

    public void setBowLanternType(int lanternType) {
        this.entityData.set(BOW_LANTERN_TYPE, Mth.clamp(lanternType, 0, 2));
    }

    public boolean hasCopperHull() {
        return this.entityData.get(COPPER_HULL);
    }

    public void setCopperHull(boolean copperHull) {
        this.entityData.set(COPPER_HULL, copperHull);
    }

    public boolean hasSwivelHarpoon() {
        return this.entityData.get(HAS_SWIVEL_HARPOON);
    }

    public void setSwivelHarpoon(boolean harpoon) {
        this.entityData.set(HAS_SWIVEL_HARPOON, harpoon);
    }

    public boolean hasTrawlNet() {
        return this.entityData.get(HAS_TRAWL_NET);
    }

    public void setTrawlNet(boolean trawlNet) {
        this.entityData.set(HAS_TRAWL_NET, trawlNet);
    }

    /** 0 = none, 1 = Jade Figurine (Luck + Trawl rare), 2 = Narwhal Ivory (+10% speed & -25% dmg), 3 = Ammonite Fossil (35% faster Trawl) */
    public int getFigureheadType() {
        return this.entityData.get(FIGUREHEAD_TYPE);
    }

    public void setFigureheadType(int type) {
        this.entityData.set(FIGUREHEAD_TYPE, Mth.clamp(type, 0, 3));
    }

    public int getSyncedCargoStacks() {
        return this.entityData.get(SYNCED_CARGO_STACKS);
    }

    public boolean isCorsairShip() {
        return this.entityData.get(IS_CORSAIR_SHIP);
    }

    public void setCorsairShip(boolean corsair) {
        this.entityData.set(IS_CORSAIR_SHIP, corsair);
    }

    @Nullable
    public BlockPos getMooredPos() {
        return this.entityData.get(MOORED_POS).orElse(null);
    }

    public void setMooredPos(@Nullable BlockPos pos) {
        this.entityData.set(MOORED_POS, java.util.Optional.ofNullable(pos));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(IS_MERCHANT_SHIP, false);
        builder.define(SAIL_COLOR, -1);
        builder.define(BANNER_STACK, ItemStack.EMPTY);
        builder.define(BOW_LANTERN_TYPE, 0);
        builder.define(COPPER_HULL, false);
        builder.define(HAS_SWIVEL_HARPOON, false);
        builder.define(HAS_TRAWL_NET, false);
        builder.define(FIGUREHEAD_TYPE, 0);
        builder.define(SYNCED_CARGO_STACKS, 0);
        builder.define(IS_CORSAIR_SHIP, false);
        builder.define(MOORED_POS, java.util.Optional.empty());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("IsMerchantShip", this.isMerchantShip());
        tag.putBoolean("IsCorsairShip", this.isCorsairShip());
        if (this.caulkedTicks > 0) {
            tag.putInt("CaulkedTicks", this.caulkedTicks);
        }
        BlockPos mp = this.getMooredPos();
        if (mp != null) {
            tag.putInt("MooredX", mp.getX());
            tag.putInt("MooredY", mp.getY());
            tag.putInt("MooredZ", mp.getZ());
        }
        tag.putInt("SailColor", this.getSailColor());
        if (!this.getBannerStack().isEmpty()) {
            tag.put("BannerItem", this.getBannerStack().saveOptional(this.registryAccess()));
        }
        tag.putInt("BowLanternType", this.getBowLanternType());
        tag.putBoolean("CopperHull", this.hasCopperHull());
        tag.putBoolean("SwivelHarpoon", this.hasSwivelHarpoon());
        tag.putBoolean("TrawlNet", this.hasTrawlNet());
        tag.putInt("FigureheadType", this.getFigureheadType());
        this.addChestVehicleSaveData(tag, this.registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("IsMerchantShip")) {
            this.setMerchantShip(tag.getBoolean("IsMerchantShip"));
        }
        if (tag.contains("IsCorsairShip")) {
            this.setCorsairShip(tag.getBoolean("IsCorsairShip"));
        }
        this.caulkedTicks = Math.max(0, tag.getInt("CaulkedTicks"));
        if (tag.contains("MooredY")) {
            this.setMooredPos(new BlockPos(tag.getInt("MooredX"), tag.getInt("MooredY"), tag.getInt("MooredZ")));
        } else {
            this.setMooredPos(null);
        }
        if (tag.contains("SailColor")) {
            this.setSailColor(tag.getInt("SailColor"));
        }
        if (tag.contains("BannerItem")) {
            this.setBannerStack(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("BannerItem")));
        } else {
            this.setBannerStack(ItemStack.EMPTY);
        }
        if (tag.contains("BowLanternType")) {
            this.setBowLanternType(tag.getInt("BowLanternType"));
        }
        if (tag.contains("CopperHull")) {
            this.setCopperHull(tag.getBoolean("CopperHull"));
        }
        if (tag.contains("SwivelHarpoon")) {
            this.setSwivelHarpoon(tag.getBoolean("SwivelHarpoon"));
        }
        if (tag.contains("TrawlNet")) {
            this.setTrawlNet(tag.getBoolean("TrawlNet"));
        }
        if (tag.contains("FigureheadType")) {
            this.setFigureheadType(tag.getInt("FigureheadType"));
        }
        this.readChestVehicleSaveData(tag, this.registryAccess());
    }

    public ItemStack createDropStack() {
        ItemStack stack = new ItemStack(this.getDropItem());
        if (this.hasCustomName()) {
            stack.set(DataComponents.CUSTOM_NAME, this.getCustomName());
        }
        if (this.getSailColor() >= 0 || !this.getBannerStack().isEmpty()
                || this.getBowLanternType() > 0 || this.hasCopperHull() || this.hasSwivelHarpoon() || this.hasTrawlNet() || this.getFigureheadType() > 0) {
            CustomData existing = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CompoundTag tag = existing.copyTag();
            tag.putInt("SailColor", this.getSailColor());
            if (!this.getBannerStack().isEmpty()) {
                tag.put("BannerItem", this.getBannerStack().saveOptional(this.registryAccess()));
            }
            tag.putInt("BowLanternType", this.getBowLanternType());
            tag.putBoolean("CopperHull", this.hasCopperHull());
            tag.putBoolean("SwivelHarpoon", this.hasSwivelHarpoon());
            tag.putBoolean("TrawlNet", this.hasTrawlNet());
            tag.putInt("FigureheadType", this.getFigureheadType());
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    public void loadUpgradesFromStack(ItemStack stack) {
        if (stack.has(DataComponents.CUSTOM_NAME)) {
            this.setCustomName(stack.getHoverName());
        }
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            if (tag.contains("SailColor")) {
                this.setSailColor(tag.getInt("SailColor"));
            }
            if (tag.contains("BannerItem")) {
                this.setBannerStack(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("BannerItem")));
            }
            if (tag.contains("BowLanternType")) {
                this.setBowLanternType(tag.getInt("BowLanternType"));
            }
            if (tag.contains("CopperHull")) {
                this.setCopperHull(tag.getBoolean("CopperHull"));
            }
            if (tag.contains("SwivelHarpoon")) {
                this.setSwivelHarpoon(tag.getBoolean("SwivelHarpoon"));
            }
            if (tag.contains("TrawlNet")) {
                this.setTrawlNet(tag.getBoolean("TrawlNet"));
            }
            if (tag.contains("FigureheadType")) {
                this.setFigureheadType(tag.getInt("FigureheadType"));
            }
        }
    }

    public static void awardFlagshipAdvancement(Player player) {
        if (player instanceof ServerPlayer serverPlayer && serverPlayer.getServer() != null) {
            net.minecraft.advancements.AdvancementHolder adv = serverPlayer.getServer().getAdvancements()
                    .get(ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "flagship_armada"));
            if (adv != null) {
                for (String criterion : adv.value().criteria().keySet()) {
                    serverPlayer.getAdvancements().award(adv, criterion);
                }
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (com.lexovian.currentsoftrade.item.NauticalChartItem.tryUseAboard(player, hand, this)) {
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        // If this is the Wandering Trader's ship, players cannot board it.
        // Instead, right-clicking opens the trader's trading screen if sailor is present!
        if (this.isCorsairShip()) {
            return InteractionResult.PASS;
        }
        if (this.isMerchantShip()) {
            for (Entity p : this.getPassengers()) {
                if (p instanceof WanderingSailorEntity sailor) {
                    return sailor.mobInteract(player, hand);
                }
            }
            return InteractionResult.PASS;
        }

        // Allow firing broadside cannons smoothly when clicking the deck/hull with a Cannonball (Sloop, Brig & Galleon)
        if (player.getItemInHand(hand).getItem() instanceof com.lexovian.currentsoftrade.item.CannonballItem) {
            return InteractionResult.PASS;
        }

        // Check ship customization items FIRST (works whether normal-clicking or Shift+Right-Clicking!)
        InteractionResult customResult = this.tryApplyCustomization(player, hand);
        if (customResult.consumesAction()) {
            return customResult;
        }

        // Sneak + Right-Click opens the 18-slot Captain's Hold
        if (player.isSecondaryUseActive()) {
            return this.interactWithContainerVehicle(player);
        }

        return super.interact(player, hand);
    }

    public static boolean isShipCustomizationItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item instanceof DyeItem
                || stack.is(CurrentsofTrade.TYRIAN_PURPLE.get())
                || stack.is(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get())
                || item instanceof BannerItem
                || stack.is(Items.WATER_BUCKET)
                || stack.is(Items.SPONGE)
                || stack.is(Items.WET_SPONGE)
                || stack.is(Items.SHEARS)
                || stack.is(Items.LANTERN)
                || stack.is(Items.SOUL_LANTERN)
                || stack.is(Items.COPPER_BLOCK)
                || stack.is(Items.WAXED_COPPER_BLOCK)
                || stack.is(CurrentsofTrade.SWIVEL_HARPOON.get())
                || stack.is(CurrentsofTrade.TRAWL_NET.get())
                || stack.is(CurrentsofTrade.JADE_FIGURINE.get())
                || stack.is(CurrentsofTrade.NARWHAL_IVORY.get())
                || stack.is(CurrentsofTrade.AMMONITE_FOSSIL.get())
                || stack.is(CurrentsofTrade.SHIP_REPAIR_KIT.get());
    }

    /**
     * Allows players to dye sails, mount banners/pennants ("flama"), or attach lanterns/copper
     * even when standing on deck, riding the ship, or aiming high up at the 16-block mast and sails
     * (above the 0.85m hull collision box).
     */
    public static boolean tryCustomizeNearbyShip(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!isShipCustomizationItem(held)) return false;

        Entity rootVehicle = player.getRootVehicle();
        if (rootVehicle instanceof SloopEntity sloop && !sloop.isMerchantShip() && !sloop.isCorsairShip()) {
            return sloop.tryApplyCustomization(player, hand).consumesAction();
        }
        if (rootVehicle instanceof CargoBoatEntity cargo && cargo.isPlayerControlled()) {
            return cargo.tryApplyCustomization(player, hand).consumesAction();
        }
        if (rootVehicle instanceof TradeBoatEntity tradeBoat && !tradeBoat.isWanderingTraderShip() && !tradeBoat.isVoyageShip()) {
            return tradeBoat.tryApplyCustomization(player, hand).consumesAction();
        }

        Vec3 eye = player.getEyePosition();
        Vec3 reachEnd = eye.add(player.getViewVector(1.0F).scale(9.0));
        AABB searchArea = player.getBoundingBox().inflate(11.0, 22.0, 11.0);

        java.util.List<Entity> candidates = player.level().getEntities(player, searchArea,
                e -> (e instanceof SloopEntity s && !s.isMerchantShip() && !s.isCorsairShip())
                        || (e instanceof CargoBoatEntity c && c.isPlayerControlled())
                        || (e instanceof TradeBoatEntity tb && !tb.isWanderingTraderShip() && !tb.isVoyageShip()));

        Entity bestShip = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Entity candidate : candidates) {
            // Full 3D volume covering hull + towering masts & sails (including Brig, Cargo & Galleon)
            AABB sailAndHullBox = new AABB(
                    candidate.getX() - 4.8, candidate.getY() - 0.5, candidate.getZ() - 4.8,
                    candidate.getX() + 4.8, candidate.getY() + 22.0, candidate.getZ() + 4.8
            );
            boolean hitRay = sailAndHullBox.clip(eye, reachEnd).isPresent() || sailAndHullBox.contains(eye);
            boolean standingOnDeck = candidate.getBoundingBox().inflate(4.4, 2.6, 4.4).contains(player.position());
            if (hitRay || standingOnDeck) {
                double dSq = candidate.distanceToSqr(player);
                if (dSq < bestDistSq) {
                    bestDistSq = dSq;
                    bestShip = candidate;
                }
            }
        }

        if (bestShip instanceof SloopEntity sloop) {
            return sloop.tryApplyCustomization(player, hand).consumesAction();
        }
        if (bestShip instanceof CargoBoatEntity cargo && cargo.isPlayerControlled()) {
            return cargo.tryApplyCustomization(player, hand).consumesAction();
        }
        if (bestShip instanceof TradeBoatEntity tradeBoat) {
            return tradeBoat.tryApplyCustomization(player, hand).consumesAction();
        }
        return false;
    }

    public InteractionResult tryApplyCustomization(Player player, InteractionHand hand) {
        if (this.isMerchantShip() || this.isCorsairShip()) return InteractionResult.PASS;
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) return InteractionResult.PASS;

        // 0. Ship Repair Kit (patch hull right on the water)
        if (com.lexovian.currentsoftrade.item.ShipRepairKitItem.tryRepairShip(player, this, held)) {
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 1. Dye Sails (16 DyeColors, Royal Tyrian Purple, or Dragon's Blood Red)
        if (held.getItem() instanceof DyeItem || held.is(CurrentsofTrade.TYRIAN_PURPLE.get()) || held.is(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get())) {
            DyeColor color;
            Component colorName;
            if (held.is(CurrentsofTrade.TYRIAN_PURPLE.get())) {
                color = DyeColor.PURPLE;
                colorName = Component.translatable("color.currents_of_trade.tyrian_purple");
            } else if (held.is(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get())) {
                color = DyeColor.RED;
                colorName = Component.translatable("color.currents_of_trade.dragons_blood");
            } else {
                color = ((DyeItem) held.getItem()).getDyeColor();
                colorName = Component.translatable("color.minecraft." + color.getName());
            }
            if (this.getSailColor() != color.getId()) {
                if (!this.level().isClientSide) {
                    this.setSailColor(color.getId());
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    this.level().playSound(null, this.blockPosition(), SoundEvents.DYE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
                    String key = "message.currents_of_trade.sloop_dyed";
                    player.displayClientMessage(Component.translatable(key, colorName), true);
                    this.awardFlagshipAdvancement(player);
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        // 2. Wash Dyed Sails (Water Bucket or Sponge)
        if ((held.is(Items.WATER_BUCKET) || held.is(Items.SPONGE) || held.is(Items.WET_SPONGE)) && this.getSailColor() >= 0) {
            if (!this.level().isClientSide) {
                this.setSailColor(-1);
                this.level().playSound(null, this.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.PLAYERS, 1.0F, 1.1F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.sloop_washed"), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 3. Mount Banner / Pennant ("Flama") on Main Sail & Masthead
        if (held.getItem() instanceof BannerItem) {
            if (!this.level().isClientSide) {
                if (!this.getBannerStack().isEmpty() && !player.getAbilities().instabuild) {
                    player.getInventory().placeItemBackInInventory(this.getBannerStack().copy());
                }
                this.setBannerStack(held.copyWithCount(1));
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.level().playSound(null, this.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.sloop_banner_mounted"), true);
                this.awardFlagshipAdvancement(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 4. Remove Figurehead / Trawl Net / Swivel Harpoon (Sneak + Shears), Banner, or Bow Lantern with Shears
        if (held.is(Items.SHEARS) && (((this.getFigureheadType() > 0 || this.hasTrawlNet() || this.hasSwivelHarpoon()) && player.isSecondaryUseActive()) || !this.getBannerStack().isEmpty() || this.getBowLanternType() > 0)) {
            if (!this.level().isClientSide) {
                if (this.getFigureheadType() > 0 && player.isSecondaryUseActive()) {
                    if (!player.getAbilities().instabuild) {
                        Item figItem = this.getFigureheadType() == 1 ? CurrentsofTrade.JADE_FIGURINE.get()
                                : this.getFigureheadType() == 2 ? CurrentsofTrade.NARWHAL_IVORY.get()
                                : CurrentsofTrade.AMMONITE_FOSSIL.get();
                        player.getInventory().placeItemBackInInventory(new ItemStack(figItem));
                    }
                    this.setFigureheadType(0);
                    this.level().playSound(null, this.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.figurehead_removed"), true);
                } else if (this.hasTrawlNet() && player.isSecondaryUseActive()) {
                    if (!player.getAbilities().instabuild) {
                        player.getInventory().placeItemBackInInventory(new ItemStack(CurrentsofTrade.TRAWL_NET.get()));
                    }
                    this.setTrawlNet(false);
                    this.level().playSound(null, this.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.trawl_net_removed"), true);
                } else if (this.hasSwivelHarpoon() && player.isSecondaryUseActive()) {
                    if (!player.getAbilities().instabuild) {
                        player.getInventory().placeItemBackInInventory(new ItemStack(CurrentsofTrade.SWIVEL_HARPOON.get()));
                    }
                    this.setSwivelHarpoon(false);
                    this.level().playSound(null, this.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.harpoon_removed"), true);
                } else if (!this.getBannerStack().isEmpty()) {
                    if (!player.getAbilities().instabuild) {
                        player.getInventory().placeItemBackInInventory(this.getBannerStack().copy());
                    }
                    this.setBannerStack(ItemStack.EMPTY);
                    this.level().playSound(null, this.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.sloop_banner_removed"), true);
                } else if (this.getBowLanternType() > 0) {
                    if (!player.getAbilities().instabuild) {
                        Item lanternItem = this.getBowLanternType() == 2 ? Items.SOUL_LANTERN : Items.LANTERN;
                        player.getInventory().placeItemBackInInventory(new ItemStack(lanternItem));
                    }
                    this.setBowLanternType(0);
                    this.level().playSound(null, this.blockPosition(), SoundEvents.LANTERN_BREAK, SoundSource.PLAYERS, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.sloop_lantern_removed"), true);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 5. Mount Bow Lantern or Soul Lantern
        if (held.is(Items.LANTERN) || held.is(Items.SOUL_LANTERN)) {
            int newType = held.is(Items.SOUL_LANTERN) ? 2 : 1;
            if (this.getBowLanternType() != newType) {
                if (!this.level().isClientSide) {
                    Component lanternName = held.getHoverName();
                    if (this.getBowLanternType() > 0 && !player.getAbilities().instabuild) {
                        Item prevLantern = this.getBowLanternType() == 2 ? Items.SOUL_LANTERN : Items.LANTERN;
                        player.getInventory().placeItemBackInInventory(new ItemStack(prevLantern));
                    }
                    this.setBowLanternType(newType);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                    this.level().playSound(null, this.blockPosition(), SoundEvents.LANTERN_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.sloop_lantern_mounted",
                            lanternName), true);
                    this.awardFlagshipAdvancement(player);
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }

        // 6. Apply Copper-Sheathed Hull Upgrade
        if ((held.is(Items.COPPER_BLOCK) || held.is(Items.WAXED_COPPER_BLOCK)) && !this.hasCopperHull()) {
            if (!this.level().isClientSide) {
                this.setCopperHull(true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.level().playSound(null, this.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8F, 1.25F);
                this.level().playSound(null, this.blockPosition(), SoundEvents.COPPER_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.sloop_copper_sheathed"), true);
                this.awardFlagshipAdvancement(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 7. Mount Brass Swivel Harpoon on Foredeck
        if (held.is(CurrentsofTrade.SWIVEL_HARPOON.get()) && !this.hasSwivelHarpoon()) {
            if (!this.level().isClientSide) {
                this.setSwivelHarpoon(true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.level().playSound(null, this.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.75F, 1.3F);
                this.level().playSound(null, this.blockPosition(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.harpoon_mounted"), true);
                this.awardFlagshipAdvancement(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 8. Mount Shipboard Trawl Net on Stern
        if (held.is(CurrentsofTrade.TRAWL_NET.get()) && !this.hasTrawlNet()) {
            if (!this.level().isClientSide) {
                this.setTrawlNet(true);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.level().playSound(null, this.blockPosition(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1.0F, 0.9F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.trawl_net_mounted"), true);
                this.awardFlagshipAdvancement(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        // 9. Mount Ship Figurehead on Bow (Jade Figurine = 1, Narwhal Ivory = 2, Ammonite Fossil = 3)
        int newFig = held.is(CurrentsofTrade.JADE_FIGURINE.get()) ? 1
                : held.is(CurrentsofTrade.NARWHAL_IVORY.get()) ? 2
                : held.is(CurrentsofTrade.AMMONITE_FOSSIL.get()) ? 3 : 0;
        if (newFig > 0 && this.getFigureheadType() != newFig) {
            if (!this.level().isClientSide) {
                Component figName = held.getHoverName();
                if (this.getFigureheadType() > 0 && !player.getAbilities().instabuild) {
                    Item prev = this.getFigureheadType() == 1 ? CurrentsofTrade.JADE_FIGURINE.get()
                            : this.getFigureheadType() == 2 ? CurrentsofTrade.NARWHAL_IVORY.get()
                            : CurrentsofTrade.AMMONITE_FOSSIL.get();
                    player.getInventory().placeItemBackInInventory(new ItemStack(prev));
                }
                this.setFigureheadType(newFig);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.level().playSound(null, this.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.7F, 1.35F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.figurehead_mounted", figName), true);
                this.awardFlagshipAdvancement(player);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return InteractionResult.PASS;
    }

    @Override
    public void openCustomInventoryScreen(Player player) {
        if (!this.isMerchantShip() && !this.isCorsairShip()) {
            player.openMenu(this);
        }
    }

    // --- ContainerEntity Implementation (18-Slot Captain's Hold) ---

    @Override public NonNullList<ItemStack> getItemStacks() { return this.itemStacks; }
    @Override public void clearItemStacks() { this.itemStacks = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY); }
    @Override public int getContainerSize() { return SLOOP_CARGO_SLOTS; }
    @Override public ItemStack getItem(int slot) { return this.getChestVehicleItem(slot); }
    @Override public ItemStack removeItem(int slot, int amount) { return this.removeChestVehicleItem(slot, amount); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return this.removeChestVehicleItemNoUpdate(slot); }
    @Override public void setItem(int slot, ItemStack stack) { this.setChestVehicleItem(slot, stack); }
    @Override public SlotAccess getSlot(int slot) { return this.getChestVehicleSlot(slot); }
    @Override public void setChanged() {}
    @Override public boolean stillValid(Player player) { return this.isChestVehicleStillValid(player); }
    @Override public void clearContent() { this.clearChestVehicleContent(); }
    @Nullable @Override public ResourceKey<LootTable> getLootTable() { return this.lootTable; }
    @Override public void setLootTable(@Nullable ResourceKey<LootTable> lootTable) { this.lootTable = lootTable; }
    @Override public long getLootTableSeed() { return this.lootTableSeed; }
    @Override public void setLootTableSeed(long seed) { this.lootTableSeed = seed; }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (this.lootTable != null && player.isSpectator()) return null;
        this.unpackChestVehicleLootTable(playerInventory.player);
        int size = this.getContainerSize();
        if (size >= 54) {
            return new ChestMenu(MenuType.GENERIC_9x6, containerId, playerInventory, this, 6);
        } else if (size >= 27) {
            return new ChestMenu(MenuType.GENERIC_9x3, containerId, playerInventory, this, 3);
        }
        return new ChestMenu(MenuType.GENERIC_9x2, containerId, playerInventory, this, 2);
    }

    public int getShipMaxHealth() {
        return 120;
    }

    protected float getBaseDamageMultiplier() {
        return 1.0F;
    }

    protected double getBaseSpeedBoost() {
        return 1.0D;
    }

    /** Steering responsiveness multiplier applied to vanilla Boat turn delta (higher = tighter/faster turns). */
    protected float getTurnDamping() {
        return 0.24F; // Nimble coastal cutter
    }

    /** Base unboosted cruising top speed in blocks/tick on water. */
    protected double getBaseMaxSpeed() {
        return 0.34D; // ~6.8 blocks/s
    }

    /** Forward acceleration thrust multiplier (higher = snappier launch from standstill). */
    protected double getAccelerationScale() {
        return 1.20D;
    }

    /** Per-tick water momentum retention (higher = heavier hull that glides longer when coasting). */
    protected double getWaterInertia() {
        return 0.88D;
    }

    /**
     * Unified player-sailing physics for all 5 vessel classes:
     * distinct rudder turn speed, sail acceleration, hull inertia/coasting, keel tracking, and speed cap.
     */
    public static void applyShipSailingPhysics(
            Boat ship,
            float prevYaw,
            Vec3 prevMotion,
            float turnDamping,
            double baseMaxSpeed,
            double accelScale,
            double waterInertia,
            double speedMult
    ) {
        // 1. Vessel-specific rudder turn rate (A/D keys)
        float rawTurnDelta = Mth.wrapDegrees(ship.getYRot() - prevYaw);
        if (Math.abs(rawTurnDelta) > 0.001F) {
            float dampedTurn = rawTurnDelta * turnDamping;
            ship.setYRot(prevYaw + dampedTurn);
            ship.yRotO = prevYaw;
        }

        // 2. Water acceleration, hull inertia & cruising speed cap (client-authoritative rider tick)
        if (!ship.isControlledByLocalInstance() || ship.horizontalCollision) {
            return;
        }
        boolean onWater = ship.isInWater()
                || ship.level().getFluidState(ship.blockPosition()).is(FluidTags.WATER)
                || ship.level().getFluidState(ship.blockPosition().below()).is(FluidTags.WATER);
        if (!onWater) {
            return;
        }

        Vec3 afterMotion = ship.getDeltaMovement();
        // Extract vanilla thrust added inside super.tick() (vanilla water drag is 0.90)
        double thrustX = afterMotion.x - prevMotion.x * 0.90D;
        double thrustZ = afterMotion.z - prevMotion.z * 0.90D;
        double thrustMag = Math.hypot(thrustX, thrustZ);

        double yawRad = Math.toRadians(ship.getYRot());
        double fwdX = -Math.sin(yawRad);
        double fwdZ =  Math.cos(yawRad);
        double thrustDotFwd = thrustX * fwdX + thrustZ * fwdZ;

        // Keep braking/reversing (S key) responsive even on heavy Cargo/Galleon hulls
        double effectiveAccel = (thrustDotFwd < -0.0005D)
                ? Math.max(accelScale, 0.90D)
                : (accelScale * speedMult);

        double newVx = prevMotion.x * waterInertia + thrustX * effectiveAccel;
        double newVz = prevMotion.z * waterInertia + thrustZ * effectiveAccel;

        // Gentle keel tracking under sail so heavy hulls carve clean nautical arcs instead of sliding sideways
        double newSpd = Math.hypot(newVx, newVz);
        if (newSpd > 0.01D && thrustDotFwd > 0.001D) {
            double keelAlign = 0.22D;
            newVx = newVx * (1.0D - keelAlign) + (fwdX * newSpd) * keelAlign;
            newVz = newVz * (1.0D - keelAlign) + (fwdZ * newSpd) * keelAlign;
            newSpd = Math.hypot(newVx, newVz);
        }

        double maxSpeed = baseMaxSpeed * speedMult;
        if (newSpd > maxSpeed && newSpd > 1.0E-6D) {
            double scale = maxSpeed / newSpd;
            newVx *= scale;
            newVz *= scale;
            newSpd = maxSpeed;
        }

        if (newSpd < 0.0025D && thrustMag < 0.001D) {
            newVx = 0.0D;
            newVz = 0.0D;
        }

        ship.setDeltaMovement(newVx, afterMotion.y, newVz);
    }

    protected double getBowLanternForwardOffset() {
        return 4.96D;
    }

    protected double getBowLanternYOffset() {
        return 1.56D;
    }

    @Override
    public boolean canCollideWith(Entity entity) {
        // Never collide with our own multipart deck sections or let players stall ship motion
        if (entity instanceof ShipPart<?> part && part.getParent() == this) return false;
        if (entity instanceof Player) return false;
        return super.canCollideWith(entity);
    }

    @Override
    public float maxUpStep() {
        return 0.0F;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            return false;
        }
        if (this.isCorsairShip() && source.getEntity() instanceof net.minecraft.world.entity.monster.Enemy) {
            return false;
        }
        if (this.level().isClientSide || this.isRemoved()) {
            return true;
        }
        this.setHurtDir(-this.getHurtDir());
        this.setHurtTime(10);
        this.markHurt();
        this.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ENTITY_DAMAGE, source.getEntity());

        boolean instantBreak = source.getEntity() instanceof Player p && p.getAbilities().instabuild;
        int maxHp = this.getShipMaxHealth();
        float effectiveAmount = amount;
        if (!instantBreak) {
            if (!this.isCorsairShip() && !this.isMerchantShip()
                    && source.getEntity() instanceof Player p && p.isSecondaryUseActive()) {
                // Sneak + Left-Click lets survival captains pack up their own ship in 2 hits
                effectiveAmount = maxHp * 0.55F;
            } else {
                effectiveAmount *= this.getBaseDamageMultiplier();
                if (this.hasCopperHull()) {
                    effectiveAmount *= 0.5F;
                }
                if (this.getFigureheadType() == 2) {
                    effectiveAmount *= 0.75F;
                }
                if (this.caulkedTicks > 0) {
                    effectiveAmount *= 0.6F;
                }
            }
        }

        float scaledDamage = (effectiveAmount / (float) maxHp) * 40.0F;
        this.setDamage(this.getDamage() + scaledDamage);
        this.lastHullHurtTick = this.tickCount;

        if (instantBreak || this.getDamage() >= 40.0F) {
            this.destroy(source);
        }
        return true;
    }

    @Override
    public Item getDropItem() {
        // Merchant ship drops nothing when broken or destroyed!
        return (this.isMerchantShip() || this.isCorsairShip()) ? Items.AIR : CurrentsofTrade.SLOOP_ITEM.get();
    }

    @Override
    protected void destroy(DamageSource source) {
        if (this.isCorsairShip()) {
            if (this.level() instanceof ServerLevel sl) {
                ServerPlayer victor = source.getEntity() instanceof ServerPlayer sp ? sp : null;
                if (!this.corsairSpoilsDropped) { this.corsairSpoilsDropped = true; com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.dropCorsairSpoils(sl, this, victor); }
            }
            this.ejectPassengers();
            this.discard();
            return;
        }
        // Trigger Voyage Cargo Insurance payout if a hostile Corsair/mob sinks a player's ship
        if (!this.isMerchantShip() && this.level() instanceof ServerLevel sl
                && com.lexovian.currentsoftrade.world.market.HarborEconomyData.isHostileCorsairLoss(source)) {
            com.lexovian.currentsoftrade.world.market.HarborEconomyData econ =
                    com.lexovian.currentsoftrade.world.market.HarborEconomyData.get(sl);
            ServerPlayer insured = econ.findInsuredPlayer(sl, this);
            if (insured != null) {
                int lostCargoVal = com.lexovian.currentsoftrade.world.market.PortExchangeCatalog.estimateContainerValue(this);
                econ.claimCorsairLossInsurance(sl, insured, lostCargoVal);
            }
        }
        this.destroy(this.getDropItem());
    }

    @Override
    public void destroy(Item dropItem) {
        if (this.isMerchantShip()) {
            // Eject passengers and silently discard without dropping any item
            this.ejectPassengers();
            this.discard();
            return;
        }
        Containers.dropContents(this.level(), this, this);
        if (dropItem != Items.AIR && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            this.spawnAtLocation(this.createDropStack());
        }
        this.discard();
    }

    @Override
    public Component getTypeName() {
        return Component.translatable("entity.currents_of_trade.sloop");
    }

    @Override
    public Component getName() {
        Component customName = this.getCustomName();
        return customName != null ? customName : this.getTypeName();
    }

    @Override
    public Component getDisplayName() {
        Component customName = this.getCustomName();
        return customName != null ? customName : Component.translatable("gui.currents_of_trade.sloop_hold");
    }

    @Override
    public void tick() {
        double prevShipX = this.getX();
        double prevShipY = this.getY();
        double prevShipZ = this.getZ();
        float prevYaw = this.getYRot();
        Vec3 prevMotion = this.getDeltaMovement();
        float prevHullDmg = this.getDamage();
        super.tick();
        if (!this.level().isClientSide) {
            // Override vanilla Boat's rapid 1.0/tick damage decay so naval battles have persistent hull HP
            if (this.isCorsairShip()) {
                this.setDamage(prevHullDmg);
            } else if (prevHullDmg > 0.0F) {
                if (this.tickCount - this.lastHullHurtTick > 300) {
                    this.setDamage(Math.max(0.0F, prevHullDmg - 0.025F));
                } else {
                    this.setDamage(prevHullDmg);
                }
            }
        }

        // 1. Vessel-specific sailing feel (steering, acceleration, hull inertia, speed boosts & cap):
        boolean hasTricorne = false;
        LivingEntity captain = this.getControllingPassenger();
        if (captain instanceof Player player) {
            hasTricorne = player.getItemBySlot(EquipmentSlot.HEAD).is(CurrentsofTrade.CAPTAINS_TRICORNE.get());
        }
        int lanternType = this.getBowLanternType();
        boolean isNightOrStorm = !this.level().isDay() || this.level().isRaining();
        boolean hasCopper = this.hasCopperHull();
        boolean hasSoulLanternBoost = (lanternType == 2 && isNightOrStorm);
        int figurehead = this.getFigureheadType();
        boolean hasTradeWind = com.lexovian.currentsoftrade.world.market.TradeWinds.hasFavorableTradeWind(this.level(), this.getYRot());

        if (!this.isCorsairShip() && !this.isMerchantShip() && captain instanceof Player) {
            double speedMult = (this.tailwindTicks > 0 ? 1.20D : 1.0D)
                    * (hasTricorne ? 1.12D : 1.0D)
                    * (hasCopper ? 1.15D : 1.0D)
                    * (hasSoulLanternBoost ? 1.10D : 1.0D)
                    * (hasTradeWind ? 1.15D : 1.0D)
                    * (figurehead == 2 ? 1.10D : 1.0D);
            applyShipSailingPhysics(
                    this,
                    prevYaw,
                    prevMotion,
                    this.getTurnDamping(),
                    this.getBaseMaxSpeed(),
                    this.getAccelerationScale(),
                    this.getWaterInertia(),
                    speedMult
            );
        }

        // 2. Forward vector for bow effects:
        double yawRad = Math.toRadians(this.getYRot());
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);
        double prowX = this.getX() - 2.10 * sin;
        double prowZ = this.getZ() + 2.10 * cos;

        // 3. Anti-sinking buoyancy protection:
        // Guarantees the ship always floats gracefully at the true water surface and can never sink!
        BlockPos pos = this.blockPosition();
        BlockPos surfacePos = null;
        if (this.level().getFluidState(pos).is(FluidTags.WATER)) {
            surfacePos = pos;
        } else if (this.level().getFluidState(pos.below()).is(FluidTags.WATER)) {
            surfacePos = pos.below();
        }
        if (surfacePos != null) {
            for (int up = 0; up < 16; up++) {
                BlockPos above = surfacePos.above();
                if (this.level().getFluidState(above).is(FluidTags.WATER)) {
                    surfacePos = above;
                } else {
                    break;
                }
            }
            FluidState topFluid = this.level().getFluidState(surfacePos);
            double waterSurfaceY = surfacePos.getY() + topFluid.getHeight(this.level(), surfacePos);

            double targetY = waterSurfaceY - 0.35;
            if (this.getY() < waterSurfaceY - 0.75) {
                BlockPos floatPos = BlockPos.containing(this.getX(), waterSurfaceY + 0.05, this.getZ());
                if (this.level().getBlockState(floatPos).getCollisionShape(this.level(), floatPos).isEmpty()) {
                    this.setPos(this.getX(), waterSurfaceY - 0.10, this.getZ());
                    Vec3 motion = this.getDeltaMovement();
                    this.setDeltaMovement(motion.x, Math.max(0.0, motion.y), motion.z);
                    this.setOnGround(false);
                }
            } else if (this.getY() < targetY) {
                Vec3 motion = this.getDeltaMovement();
                double upwardCorrection = Math.min(0.25, (targetY - this.getY()) * 0.6);
                this.setDeltaMovement(motion.x, Math.max(motion.y, upwardCorrection), motion.z);
                this.setOnGround(false);
            }
        }

        // 4. Storm dynamic sea spray & Bow Lantern effects:
        if (this.level().isClientSide && this.level().isThundering() && this.getDeltaMovement().horizontalDistanceSqr() > 0.005) {
            double sprayX = prowX + (this.random.nextDouble() - 0.5) * 1.2;
            double sprayZ = prowZ + (this.random.nextDouble() - 0.5) * 1.2;
            this.level().addParticle(ParticleTypes.SPLASH, sprayX, this.getY() + 0.3, sprayZ, 0.0, 0.15, 0.0);
            if (this.random.nextFloat() < 0.3F) {
                this.level().addParticle(ParticleTypes.BUBBLE, sprayX, this.getY() + 0.1, sprayZ, 0.0, 0.05, 0.0);
            }
        }

        if (lanternType > 0) {
            if (this.level().isClientSide && this.random.nextFloat() < 0.25F) {
                double lanternFwd = this.getBowLanternForwardOffset();
                double lanternX = this.getX() - lanternFwd * sin + (this.random.nextDouble() - 0.5) * 0.15;
                double lanternZ = this.getZ() + lanternFwd * cos + (this.random.nextDouble() - 0.5) * 0.15;
                this.level().addParticle(
                        lanternType == 2 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                        lanternX, this.getY() + this.getBowLanternYOffset(), lanternZ, 0.0, 0.01, 0.0
                );
            }
            if (!this.level().isClientSide && isNightOrStorm && this.tickCount % 20 == 0) {
                for (Entity passenger : this.getPassengers()) {
                    if (passenger instanceof Player rider) {
                        rider.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, true));
                    }
                }
            }
        }

        // 5. Tailwind/caulked timers & sailing boost trail particles:
        if (this.tailwindTicks > 0) {
            this.tailwindTicks--;
        }
        if (this.caulkedTicks > 0) {
            this.caulkedTicks--;
        }

        if (this.level().isClientSide
                && (this.tailwindTicks > 0 || hasSoulLanternBoost || hasTradeWind)
                && this.getDeltaMovement().horizontalDistanceSqr() > 0.002
                && this.random.nextFloat() < 0.35F) {
            this.level().addParticle(hasSoulLanternBoost ? ParticleTypes.SOUL_FIRE_FLAME : (hasTradeWind ? ParticleTypes.CLOUD : ParticleTypes.GLOW),
                    this.getX() + (this.random.nextDouble() - 0.5) * 2.0,
                    this.getY() + 0.65,
                    this.getZ() + (this.random.nextDouble() - 0.5) * 2.0,
                    0.0, 0.03, 0.0);
        }

        if (!this.level().isClientSide && figurehead == 1 && this.tickCount % 40 == 0) {
            for (Entity passenger : this.getPassengers()) {
                if (passenger instanceof Player rider) {
                    rider.addEffect(new MobEffectInstance(MobEffects.LUCK, 120, 0, true, false, true));
                }
            }
        }

        // 6. Brass Swivel Harpoon defense, Shipboard Trawl Net & Bosun's Whistle shoreline glide
        if (!this.level().isClientSide) {
            if (this.tickCount % 10 == 0) {
                int used = 0;
                for (int i = 0; i < this.getContainerSize(); i++) {
                    if (!this.getItem(i).isEmpty()) used++;
                }
                this.entityData.set(SYNCED_CARGO_STACKS, used);
            }
            if (this.hasSwivelHarpoon()) {
                com.lexovian.currentsoftrade.item.SwivelHarpoonItem.tickShipHarpoonDefense(this);
            }
            if (this.hasTrawlNet() && !this.isMerchantShip()) {
                com.lexovian.currentsoftrade.item.TrawlNetItem.tickShipTrawlNet(this, this, figurehead);
            }
            this.tickSummonGlide();
            this.tickCorsairAI();
        }
        this.tickMooringTether();

        // Keep center bounding box and multi-part deck sections synchronized
        this.setBoundingBox(this.makeBoundingBox());
        ShipPart.updateShipDeckParts(this, this.subEntities);
        ShipPart.supportDeckEntities(this, this.subEntities, prevShipX, prevShipY, prevShipZ, prevYaw);
    }

    private int tailwindTicks = 0;
    @Nullable private Vec3 summonTarget = null;
    private int summonTicks = 0;

    public void summonToward(Vec3 target) {
        this.summonTarget = target;
        this.summonTicks = 120;
    }

    private void tickSummonGlide() {
        if (this.summonTicks <= 0 || this.summonTarget == null) return;
        if (this.isVehicle() || this.isMerchantShip()) {
            this.summonTicks = 0;
            this.summonTarget = null;
            return;
        }
        this.summonTicks--;
        double dx = this.summonTarget.x - this.getX();
        double dz = this.summonTarget.z - this.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist <= 2.3D || this.summonTicks <= 0) {
            Vec3 cur = this.getDeltaMovement();
            this.setDeltaMovement(cur.x * 0.25D, cur.y, cur.z * 0.25D);
            this.summonTicks = 0;
            this.summonTarget = null;
            return;
        }
        double nx = dx / dist;
        double nz = dz / dist;
        BlockPos ahead = BlockPos.containing(this.getX() + nx * 1.5D, this.getY(), this.getZ() + nz * 1.5D);
        if (!this.level().getFluidState(ahead).is(FluidTags.WATER)
                && !this.level().getFluidState(ahead.below()).is(FluidTags.WATER)) {
            this.summonTicks = 0;
            this.summonTarget = null;
            return;
        }
        float desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
        float diff = Mth.wrapDegrees(desiredYaw - this.getYRot());
        this.setYRot(this.getYRot() + Mth.clamp(diff, -8.0F, 8.0F));
        double speed = Math.min(0.24D, Math.max(0.08D, dist * 0.05D));
        Vec3 cur = this.getDeltaMovement();
        this.setDeltaMovement(nx * speed, cur.y, nz * speed);
        this.hasImpulse = true;
    }


    private int corsairAgeTicks = 0;
    private boolean corsairSpoilsDropped = false;
    private int corsairBroadsideCooldown = 60;
    private int corsairArrowCooldown = 45;
    private int corsairWindupTicks = 0;
    private boolean corsairWindupStarboard = true;
    private int corsairOrbitSign = 1;
    private int corsairOrbitSwitchTicks = 240;
    private int corsairBoardCooldown = 100;
    private int lastHullHurtTick = -1000;
    private int caulkedTicks = 0;

    public int getCaulkedTicks() {
        return this.caulkedTicks;
    }

    public void applyHullCaulking(int ticks) {
        this.caulkedTicks = Math.max(this.caulkedTicks, ticks);
    }

    private void tickMooringTether() {
        BlockPos mp = this.getMooredPos();
        if (mp == null) return;

        // If bollard was removed or captain boards to sail away, cast off cleanly
        if (!this.level().isClientSide) {
            if (!this.level().isLoaded(mp)) return;
            if (!(this.level().getBlockState(mp).getBlock() instanceof com.lexovian.currentsoftrade.block.MooringBollardBlock)) {
                this.setMooredPos(null);
                return;
            }
            if (this.getControllingPassenger() instanceof Player captain && this.getDeltaMovement().horizontalDistanceSqr() > 0.015D) {
                this.setMooredPos(null);
                this.level().playSound(null, mp, SoundEvents.LEASH_KNOT_BREAK, SoundSource.BLOCKS, 0.9F, 1.0F);
                if (captain instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.currents_of_trade.bollard_cast_off"), true);
                }
                return;
            }
            double bx = mp.getX() + 0.5D;
            double bz = mp.getZ() + 0.5D;
            double dx = bx - this.getX();
            double dz = bz - this.getZ();
            double dist = Math.hypot(dx, dz);
            if (dist > 16.0D) {
                this.setMooredPos(null);
                return;
            }
            if (!this.isVehicle()) {
                Vec3 cur = this.getDeltaMovement();
                double vx = cur.x * 0.72D;
                double vz = cur.z * 0.72D;
                if (dist > 5.5D) {
                    vx += (dx / dist) * 0.035D;
                    vz += (dz / dist) * 0.035D;
                }
                this.setDeltaMovement(vx, cur.y, vz);
            }
        }
    }

    private void tickCorsairAI() {
        if (!this.isCorsairShip() || !(this.level() instanceof ServerLevel sl)) return;
        this.corsairAgeTicks++;
        if (sl.getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL || this.corsairAgeTicks > 14400) {
            for (Entity p : new java.util.ArrayList<>(this.getPassengers())) {
                if (!(p instanceof Player)) p.discard();
            }
            this.discard();
            return;
        }
        // Check active hostile crew aboard
        LivingEntity gunner = null;
        net.minecraft.world.entity.monster.Vindicator meleeBoarder = null;
        for (Entity p : this.getPassengers()) {
            if (p.isAlive() && p instanceof LivingEntity living && !(p instanceof Player)) {
                if (gunner == null) gunner = living;
                if (living instanceof net.minecraft.world.entity.monster.Vindicator v && meleeBoarder == null) {
                    meleeBoarder = v;
                }
            }
        }
        if (gunner == null && this.corsairAgeTicks > 40) {
            if (!this.corsairSpoilsDropped) {
                this.corsairSpoilsDropped = true;
                com.lexovian.currentsoftrade.world.spawner.CorsairRaiderSpawner.dropCorsairSpoils(sl, this, null);
            }
            this.discard();
            return;
        }

        boolean isGalleon = this instanceof GalleonEntity;
        boolean isBrig = this instanceof BrigEntity;
        boolean hasHeavyCannons = isBrig || isGalleon;

        // Visual battle-damage cues: smoke below 50% hull, fire + crippled speed below 25% hull
        float dmgRatio = this.getDamage() / 40.0F;
        if (dmgRatio >= 0.50F && this.tickCount % 6 == 0) {
            sl.sendParticles(ParticleTypes.LARGE_SMOKE,
                    this.getX() + (sl.getRandom().nextDouble() - 0.5D) * 2.2D,
                    this.getY() + 1.4D,
                    this.getZ() + (sl.getRandom().nextDouble() - 0.5D) * 2.2D,
                    2, 0.25, 0.3, 0.25, 0.02);
        }
        if (dmgRatio >= 0.75F && this.tickCount % 5 == 0) {
            sl.sendParticles(ParticleTypes.FLAME,
                    this.getX() + (sl.getRandom().nextDouble() - 0.5D) * 2.0D,
                    this.getY() + 1.2D,
                    this.getZ() + (sl.getRandom().nextDouble() - 0.5D) * 2.0D,
                    3, 0.25, 0.25, 0.25, 0.03);
        }

        // Initialize deterministic initial orbit direction per ship
        if (this.corsairAgeTicks == 1) {
            this.corsairOrbitSign = (this.getId() % 2 == 0) ? 1 : -1;
            this.corsairBroadsideCooldown = isGalleon ? 50 : 65;
        }

        if (this.corsairBroadsideCooldown > 0) this.corsairBroadsideCooldown--;
        if (this.corsairArrowCooldown > 0) this.corsairArrowCooldown--;
        if (this.corsairBoardCooldown > 0) this.corsairBoardCooldown--;
        if (--this.corsairOrbitSwitchTicks <= 0) {
            this.corsairOrbitSwitchTicks = 240 + sl.getRandom().nextInt(160);
            if (sl.getRandom().nextFloat() < 0.35F) {
                this.corsairOrbitSign = -this.corsairOrbitSign;
            }
        }

        // Acquire nearest survival player within 72 blocks
        Player target = null;
        double bestDistSq = 72.0D * 72.0D;
        for (ServerPlayer sp : sl.players()) {
            if (sp.isCreative() || sp.isSpectator() || !sp.isAlive()) continue;
            double dSq = sp.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                target = sp;
            }
        }

        double baseSpeed = isGalleon ? 0.148D : (isBrig ? 0.175D : 0.185D);
        if (dmgRatio >= 0.75F) {
            baseSpeed *= 0.75D; // Crippled hull slows down
        }
        float maxTurn = isGalleon ? 3.0F : (isBrig ? 4.2F : 5.4F);

        if (target == null) {
            // Open-ocean patrol cruise when no survival target is in sight
            this.corsairWindupTicks = 0;
            float patrolYaw = this.getYRot() + 0.35F * this.corsairOrbitSign;
            float safeYaw = this.findClearWaterYaw(sl, patrolYaw, isGalleon ? 7.5D : 5.5D);
            if (!Float.isNaN(safeYaw)) {
                float diff = Mth.wrapDegrees(safeYaw - this.getYRot());
                this.setYRot(this.getYRot() + Mth.clamp(diff, -maxTurn, maxTurn));
                double rad = Math.toRadians(this.getYRot());
                Vec3 cur = this.getDeltaMovement();
                this.setDeltaMovement(-Math.sin(rad) * (baseSpeed * 0.55D), cur.y, Math.cos(rad) * (baseSpeed * 0.55D));
                this.hasImpulse = true;
            }
            return;
        }

        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double dist = Math.hypot(dx, dz);
        float angleToTarget = (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;

        // Tactical Naval State Machine:
        // - Pursuit when far (> idealMax)
        // - Broadside Orbit at combat range (idealMin..idealMax) to align gunports!
        // - Disengage slightly if too close (< idealMin) while keeping broadside angle
        double idealMin = isGalleon ? 19.0D : (isBrig ? 16.0D : 11.0D);
        double idealMax = isGalleon ? 31.0D : (isBrig ? 27.0D : 18.0D);

        float desiredYaw;
        double throttle;
        if (dist > idealMax) {
            // Pursuit: bow straight toward target
            desiredYaw = angleToTarget;
            throttle = 1.0D;
        } else if (dist < idealMin) {
            // Too close: peel away at 118° to open broadside room
            desiredYaw = Mth.wrapDegrees(angleToTarget + 118.0F * this.corsairOrbitSign);
            throttle = 0.85D;
        } else {
            // Broadside Orbit: sail roughly perpendicular (~82°–95°) so gunports point right at the target!
            double rangeNorm = (dist - idealMin) / Math.max(1.0D, idealMax - idealMin);
            float orbitOffset = (float) (96.0D - rangeNorm * 22.0D);
            desiredYaw = Mth.wrapDegrees(angleToTarget + orbitOffset * this.corsairOrbitSign);
            throttle = 0.88D;
        }

        double probeDist = isGalleon ? 7.5D : (isBrig ? 6.0D : 4.5D);
        float safeYaw = this.findClearWaterYaw(sl, desiredYaw, probeDist);
        if (!Float.isNaN(safeYaw)) {
            if (Math.abs(Mth.wrapDegrees(safeYaw - desiredYaw)) > 35.0F) {
                this.corsairOrbitSign = -this.corsairOrbitSign;
            }
            float diff = Mth.wrapDegrees(safeYaw - this.getYRot());
            this.setYRot(this.getYRot() + Mth.clamp(diff, -maxTurn, maxTurn));
            double rad = Math.toRadians(this.getYRot());
            Vec3 cur = this.getDeltaMovement();
            this.setDeltaMovement(-Math.sin(rad) * (baseSpeed * throttle), cur.y, Math.cos(rad) * (baseSpeed * throttle));
            this.hasImpulse = true;
        } else {
            // Completely boxed in by land: pivot in place to escape
            this.setYRot(this.getYRot() + maxTurn * 1.4F * this.corsairOrbitSign);
            this.corsairOrbitSign = -this.corsairOrbitSign;
        }

        // Close-quarters Boarding Leap: if player pulls right alongside a Brig or Galleon (< 8.5m), Vindicator leaps over!
        if (hasHeavyCannons && meleeBoarder != null && dist < 8.5D && this.corsairBoardCooldown <= 0 && this.getPassengers().size() >= 2) {
            this.corsairBoardCooldown = 180;
            meleeBoarder.stopRiding();
            Vec3 leap = new Vec3(dx, 0.0D, dz).normalize().scale(0.68D);
            meleeBoarder.setDeltaMovement(leap.x, 0.48D, leap.z);
            meleeBoarder.hasImpulse = true;
            meleeBoarder.setTarget(target);
            sl.playSound(null, meleeBoarder.blockPosition(), SoundEvents.VINDICATOR_CELEBRATE, SoundSource.HOSTILE, 1.2F, 0.9F);
        }

        // Telegraphed Broadside Cannon Fire for Corsair Sloop (1 cannon), Brig (2 cannons) & Dreadnought Galleon (3 cannons)
        if (gunner != null) {
            double yawRad = Math.toRadians(this.getYRot());
            double sin = Math.sin(yawRad);
            double cos = Math.cos(yawRad);
            Vec3 stbdVec = new Vec3(-cos, 0.0D, -sin);
            double invDist = dist > 0.001D ? 1.0D / dist : 0.0D;
            double sideDot = (dx * stbdVec.x + dz * stbdVec.z) * invDist;

            if (this.corsairWindupTicks > 0) {
                this.corsairWindupTicks--;
                // Fuse sparks & smoke telegraph along the firing side's gunports
                Vec3 sideDir = this.corsairWindupStarboard ? stbdVec : stbdVec.scale(-1.0D);
                double beamHalf = isGalleon ? 1.90D : (isBrig ? 1.60D : 1.20D);
                if (this.corsairWindupTicks % 4 == 0) {
                    double mx = this.getX() + sideDir.x * beamHalf;
                    double my = this.getY() + (isGalleon ? 1.15D : (isBrig ? 1.00D : 0.90D));
                    double mz = this.getZ() + sideDir.z * beamHalf;
                    sl.sendParticles(ParticleTypes.FLAME, mx, my, mz, 3, 0.55, 0.15, 0.55, 0.02);
                    sl.sendParticles(ParticleTypes.SMOKE, mx, my + 0.15, mz, 4, 0.55, 0.2, 0.55, 0.02);
                }
                if (this.corsairWindupTicks == 0) {
                    this.fireCorsairBroadside(sl, gunner, target, this.corsairWindupStarboard, isGalleon, isBrig);
                    this.corsairBroadsideCooldown = isGalleon ? 85 : (isBrig ? 105 : 125);
                    // Loose a synchronized flaming arrow volley right alongside the cannon broadside!
                    if (this.corsairArrowCooldown <= 24) {
                        if (this.fireCorsairFlamingArrows(sl, target, isGalleon, isBrig)) {
                            this.corsairArrowCooldown = isGalleon ? 58 : (isBrig ? 68 : 78);
                        }
                    }
                }
            } else if (this.corsairBroadsideCooldown <= 0 && dist >= 11.0D && dist <= (hasHeavyCannons ? 44.0D : 34.0D) && Math.abs(sideDot) >= 0.52D) {
                this.corsairWindupStarboard = sideDot > 0.0D;
                this.corsairWindupTicks = 18;
                sl.playSound(null, this.getX(), this.getY() + 1.0D, this.getZ(),
                        SoundEvents.TNT_PRIMED, SoundSource.HOSTILE, 1.1F, isGalleon ? 0.72F : (isBrig ? 0.85F : 0.98F));
            }

            // Independent flaming arrow skirmish volleys from Pillager deckhands/gunners between cannon reloads
            if (this.corsairArrowCooldown <= 0 && dist >= 8.0D && dist <= 38.0D) {
                if (this.fireCorsairFlamingArrows(sl, target, isGalleon, isBrig)) {
                    this.corsairArrowCooldown = isGalleon ? 58 : (isBrig ? 68 : 78);
                } else {
                    this.corsairArrowCooldown = 40;
                }
            }
        }
    }

    /** Fires a dramatic rain of blazing flaming arrows from living Pillager archers aboard this Corsair ship. */
    private boolean fireCorsairFlamingArrows(ServerLevel sl, Player target, boolean isGalleon, boolean isBrig) {
        int maxArchers = isGalleon ? 5 : (isBrig ? 4 : 3);
        int arrowsPerArcher = (isGalleon || isBrig) ? 3 : 2; // Sloop: up to 6, Brig: up to 12, Galleon: up to 15!
        int firedArchers = 0;
        Entity targetRoot = target.getRootVehicle();
        Vec3 targetVel = targetRoot.getDeltaMovement();
        float arrowSpeed = isGalleon ? 1.88F : (isBrig ? 1.80F : 1.72F);

        for (Entity p : this.getPassengers()) {
            if (firedArchers >= maxArchers) break;
            if (!(p instanceof net.minecraft.world.entity.monster.Pillager archer) || !archer.isAlive()) continue;

            double sx = archer.getX();
            double sy = archer.getEyeY() - 0.10D;
            double sz = archer.getZ();

            double rawDist = Math.hypot(target.getX() - sx, target.getZ() - sz);
            double flightTicks = Mth.clamp(rawDist / Math.max(0.5D, arrowSpeed), 3.0D, 28.0D);
            double aimX = target.getX() + targetVel.x * flightTicks * 0.55D;
            double aimY = target.getY(0.45D);
            double aimZ = target.getZ() + targetVel.z * flightTicks * 0.55D;

            double dx = aimX - sx;
            double dz = aimZ - sz;
            double horiz = Math.max(1.0D, Math.hypot(dx, dz));
            // Offset launch slightly outward toward target so arrows cleanly clear own mast/railing
            double launchX = sx + (dx / horiz) * 0.75D;
            double launchZ = sz + (dz / horiz) * 0.75D;
            // Arc compensation for AbstractArrow gravity (~0.05/tick^2)
            double t = horiz / arrowSpeed;
            double baseDy = (aimY - sy) + 0.5D * 0.05D * t * t;

            for (int shot = 0; shot < arrowsPerArcher; shot++) {
                float speedJitter = arrowSpeed + (sl.getRandom().nextFloat() - 0.5F) * 0.18F;
                double dy = baseDy + (sl.getRandom().nextDouble() - 0.35D) * 0.55D;
                net.minecraft.world.entity.projectile.Arrow arrow =
                        new net.minecraft.world.entity.projectile.Arrow(sl, archer, new ItemStack(Items.ARROW), null);
                arrow.setPos(launchX, sy + (shot * 0.06D), launchZ);
                arrow.setBaseDamage(2.0D);
                arrow.igniteForSeconds(100);
                arrow.pickup = net.minecraft.world.entity.projectile.AbstractArrow.Pickup.CREATIVE_ONLY;
                arrow.shoot(dx, dy, dz, speedJitter, isGalleon ? 8.5F : (isBrig ? 7.8F : 6.8F));
                sl.addFreshEntity(arrow);
            }

            sl.sendParticles(ParticleTypes.FLAME, launchX, sy, launchZ, 5, 0.16, 0.12, 0.16, 0.025);
            firedArchers++;
        }

        if (firedArchers > 0) {
            sl.playSound(null, this.getX(), this.getY() + 1.4D, this.getZ(),
                    SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 1.25F, 0.88F + sl.getRandom().nextFloat() * 0.18F);
            sl.playSound(null, this.getX(), this.getY() + 1.4D, this.getZ(),
                    SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 0.70F, 1.18F);
            return true;
        }
        return false;
    }

    private float findClearWaterYaw(ServerLevel sl, float preferredYaw, double probeDist) {
        float[] offsets = { 0.0F, 35.0F, -35.0F, 70.0F, -70.0F, 110.0F, -110.0F };
        for (float off : offsets) {
            float candidate = Mth.wrapDegrees(preferredYaw + off * this.corsairOrbitSign);
            if (this.isOpenWaterHeading(sl, candidate, probeDist)) {
                return candidate;
            }
        }
        return Float.NaN;
    }

    private boolean isOpenWaterHeading(ServerLevel sl, float yawDeg, double probeDist) {
        double rad = Math.toRadians(yawDeg);
        double fx = -Math.sin(rad);
        double fz = Math.cos(rad);
        for (double mult : new double[]{ 0.55D, 1.0D }) {
            double px = this.getX() + fx * probeDist * mult;
            double pz = this.getZ() + fz * probeDist * mult;
            BlockPos surface = BlockPos.containing(px, this.getY(), pz);
            boolean hasWater = sl.getFluidState(surface).is(FluidTags.WATER) || sl.getFluidState(surface.below()).is(FluidTags.WATER);
            boolean headClear = sl.getBlockState(surface.above()).getCollisionShape(sl, surface.above()).isEmpty();
            if (!hasWater || !headClear) {
                return false;
            }
        }
        return true;
    }

    private void fireCorsairBroadside(ServerLevel sl, LivingEntity gunner, Player target, boolean starboard, boolean isGalleon, boolean isBrig) {
        double yawRad = Math.toRadians(this.getYRot());
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);
        Vec3 stbdVec = new Vec3(-cos, 0.0D, -sin);
        Vec3 dir = starboard ? stbdVec : stbdVec.scale(-1.0D);

        double beamHalf = isGalleon ? 1.98D : (isBrig ? 1.65D : 1.56D);
        double[] forwardOffsets = isGalleon
                ? new double[]{ 2.72D, 1.67D, 0.62D, -0.44D }
                : (isBrig ? new double[]{ 2.10D, 0.96D, -0.18D } : new double[]{ 0.39D });
        float dmg = isGalleon ? 11.5F : (isBrig ? 9.5F : 8.0F);
        float velocity = isGalleon ? 2.05F : (isBrig ? 1.90F : 1.75F);

        // Predict target position slightly based on target vehicle velocity
        Entity targetRoot = target.getRootVehicle();
        Vec3 targetVel = targetRoot.getDeltaMovement();
        double rawDist = Math.hypot(target.getX() - this.getX(), target.getZ() - this.getZ());
        double flightTicks = Mth.clamp(rawDist / Math.max(0.5D, velocity), 4.0D, 26.0D);
        double aimX = target.getX() + targetVel.x * flightTicks * 0.65D;
        double aimY = target.getY() + 0.65D;
        double aimZ = target.getZ() + targetVel.z * flightTicks * 0.65D;

        for (double fwd : forwardOffsets) {
            double mx = this.getX() - fwd * sin + dir.x * beamHalf;
            double my = this.getY() + (isGalleon ? 1.18D : (isBrig ? 1.04D : 1.12D));
            double mz = this.getZ() + fwd * cos + dir.z * beamHalf;

            double tx = aimX - mx;
            double tz = aimZ - mz;
            double horiz = Math.max(1.0D, Math.hypot(tx, tz));
            // Parabolic lift compensation for CannonballEntity gravity (0.042D)
            double t = horiz / velocity;
            double ty = (aimY - my) + 0.5D * 0.042D * t * t;
            Vec3 aimVec = new Vec3(tx, ty, tz).normalize();

            CannonballEntity ball = new CannonballEntity(sl, gunner, this.getId(), dmg, true);
            ball.setPos(mx, my, mz);
            double spreadX = (sl.getRandom().nextDouble() - 0.5D) * 0.11D;
            double spreadZ = (sl.getRandom().nextDouble() - 0.5D) * 0.11D;
            ball.shoot(aimVec.x + spreadX, Mth.clamp(aimVec.y, 0.04D, 0.52D), aimVec.z + spreadZ, velocity, 4.5F);
            sl.addFreshEntity(ball);

            sl.sendParticles(ParticleTypes.FLAME, mx, my, mz, 5, 0.18, 0.15, 0.18, 0.06);
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, mx, my + 0.1, mz, 7, 0.25, 0.2, 0.25, 0.05);
        }

        sl.playSound(null, this.getX(), this.getY() + 1.0D, this.getZ(),
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, isGalleon ? 0.58F : 0.70F);
        sl.playSound(null, this.getX(), this.getY() + 1.0D, this.getZ(),
                SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.HOSTILE, 1.1F, 0.65F);
    }

    public void applyTailwind(int ticks) {
        this.tailwindTicks = Math.max(this.tailwindTicks, ticks);
    }

    public boolean hasTailwind() {
        return this.tailwindTicks > 0;
    }

    @Override
    public void push(Entity entity) {
        // Prevent swimming mobs, monsters, and animals from automatically climbing aboard on collision,
        // while never shoving players or crew standing on top of the deck
        if (entity == this || entity instanceof ShipPart<?> || this.isPassengerOfSameVehicle(entity) || entity.noPhysics || this.noPhysics) {
            return;
        }
        if (entity.getBoundingBox().minY > this.getBoundingBox().minY + 0.15D) {
            return;
        }
        if (true) {
            double d0 = entity.getX() - this.getX();
            double d1 = entity.getZ() - this.getZ();
            double d2 = Mth.absMax(d0, d1);
            if (d2 >= 0.01F) {
                d2 = Math.sqrt(d2);
                d0 /= d2;
                d1 /= d2;
                double d3 = Math.min(1.0, 1.0 / d2);
                d0 *= d3 * 0.05F;
                d1 *= d3 * 0.05F;
                if (!entity.isVehicle() && entity.isPushable()) {
                    entity.push(d0, 0.0, d1);
                }
            }
        }
    }

    @Override
    protected int getMaxPassengers() {
        return 3;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        // If this is a Merchant Sloop, nobody (players, animals, mobs) can board it except the trader itself!
        if (this.isMerchantShip()) {
            return passenger instanceof WanderingSailorEntity && this.getPassengers().isEmpty();
        }
        // If this is a hostile Corsair Ship, players can never sit in it — only its hostile crew!
        if (this.isCorsairShip()) {
            return !(passenger instanceof Player) && this.getPassengers().size() < this.getMaxPassengers();
        }

        if (this.getPassengers().size() >= this.getMaxPassengers() || this.canBoatInFluid(this.getEyeInFluidType())) {
            return false;
        }
        // Captain seat (Station 1) is strictly reserved for players (or the WanderingSailor trader).
        // Animals and regular mobs cannot board an empty ship (captain seat), and cannot exceed 2 passenger seats.
        if (!(passenger instanceof Player) && !(passenger instanceof WanderingSailorEntity)) {
            if (this.getPassengers().isEmpty()) {
                return false;
            }
            int nonPlayerCount = 0;
            for (Entity p : this.getPassengers()) {
                if (!(p instanceof Player)) {
                    nonPlayerCount++;
                }
            }
            if (nonPlayerCount >= Math.max(1, this.getMaxPassengers() - 1)) {
                return false;
            }
        }
        return true;
    }

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        // Only a Player can ever be the captain and steer the ship
        for (Entity p : this.getPassengers()) {
            if (p instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /** Returns {sideOffset, verticalOffset, forwardOffset} for non-captain passenger index (0-based). */
    protected float[] getCrewSeatOffset(int nonCaptainIndex) {
        if (nonCaptainIndex == 0) {
            return new float[]{ -0.81F, 0.72F, 0.93F };
        }
        return new float[]{  0.81F, 0.72F, 0.93F };
    }

    /** Returns {verticalOffset, forwardOffset} for the captain helm station (cleanly behind wheel under pergola canopy). */
    protected float[] getCaptainSeatOffset() {
        return new float[]{ 1.04F, -1.88F };
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!this.hasPassenger(passenger)) return;

        float sideOffset = 0.0F;
        float forwardOffset;
        float verticalOffset;

        boolean isCaptain = (this.isCorsairShip() || passenger instanceof Player || passenger instanceof WanderingSailorEntity)
                && this.getPassengers().indexOf(passenger) == 0;
        if (isCaptain) {
            float[] cap = this.getCaptainSeatOffset();
            verticalOffset = cap[0];
            forwardOffset = cap[1];
        } else {
            int nonCaptainIndex = 0;
            for (Entity p : this.getPassengers()) {
                if (p == passenger) break;
                if (!((this.isCorsairShip() || p instanceof Player || p instanceof WanderingSailorEntity) && this.getPassengers().indexOf(p) == 0)) {
                    nonCaptainIndex++;
                }
            }
            float[] seat = this.getCrewSeatOffset(nonCaptainIndex);
            sideOffset = seat[0];
            verticalOffset = seat[1];
            forwardOffset = seat[2];
        }

        float yawRad = (float) Math.toRadians(this.getYRot());
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);

        double worldX = -forwardOffset * sin + sideOffset * cos;
        double worldZ =  forwardOffset * cos + sideOffset * sin;

        callback.accept(passenger, this.getX() + worldX, this.getY() + verticalOffset, this.getZ() + worldZ);
        this.clampRotation(passenger);

        if (passenger instanceof net.minecraft.world.entity.animal.Animal) {
            int i = passenger.getId() % 2 == 0 ? 90 : 270;
            passenger.setYBodyRot(((net.minecraft.world.entity.animal.Animal) passenger).yBodyRot + (float) i);
            passenger.setYHeadRot(passenger.getYHeadRot() + (float) i);
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 deckSpot = ShipPart.findDeckDismountLocation(this, passenger);
        if (deckSpot != null) {
            return deckSpot;
        }
        return super.getDismountLocationForPassenger(passenger);
    }
}
