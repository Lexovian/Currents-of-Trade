package com.lexovian.currentsoftrade.entity;

import com.lexovian.currentsoftrade.Config;
import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class CargoBoatEntity extends TradeBoatEntity {

    // --- Constructors ---

    public CargoBoatEntity(EntityType<? extends AbstractBoat> entityType, Level level) {
        super(entityType, level, () -> CurrentsofTrade.CARGO_BOAT_ITEM.get());
        this.cruiseSpeed = (Config.CARGO_BOAT_SPEED != null) ? Config.CARGO_BOAT_SPEED.get() : 0.9;
        this.setCustomName(Component.translatable("entity.currents_of_trade.cargo_boat"));
        this.setCustomNameVisible(true);
    }

    public CargoBoatEntity(Level level, double x, double y, double z) {
        super(CurrentsofTrade.CARGO_BOAT.get(), level, () -> CurrentsofTrade.CARGO_BOAT_ITEM.get());
        this.setPos(x, y, z);
        this.xo = x;
        this.yo = y;
        this.zo = z;
        this.updateParts();
        this.cruiseSpeed = (Config.CARGO_BOAT_SPEED != null) ? Config.CARGO_BOAT_SPEED.get() : 0.9;
        this.setCustomName(Component.translatable("entity.currents_of_trade.cargo_boat"));
        this.setCustomNameVisible(true);
    }

    // --- Synched Data & Steering ---

    @Override
    protected double getBowLanternForwardOffset() {
        return 6.40D;
    }

    @Override
    protected double getBowLanternYOffset() {
        return 2.70D;
    }

    @Override
    protected float[] getCaptainSeatOffset() {
        return new float[]{ 1.00F, -1.92F };
    }

    @Override
    protected float[] getCrewSeatOffset(int nonCaptainIndex) {
        return switch (nonCaptainIndex) {
            case 0 -> new float[]{ -0.90F, 0.72F,  0.72F }; // Port waist deck flanking mainmast
            case 1 -> new float[]{  0.90F, 0.72F,  0.72F }; // Starboard waist deck flanking mainmast
            default -> new float[]{ -0.70F, 1.00F, -0.84F }; // Port quarterdeck overlooking cargo hold
        };
    }

    // --- Sailing Physics & Bounding Box (Heavy Dutch Fluyt Freighter) ---

    @Override
    protected float getTurnDamping() {
        return 0.075F; // Heavy wide freighter turns
    }

    @Override
    protected double getBaseMaxSpeed() {
        return 0.25D; // Heavy bulk displacement speed (~5.0 blocks/s)
    }

    @Override
    protected double getAccelerationScale() {
        return 0.48D; // Heavy loaded startup
    }

    @Override
    protected double getWaterInertia() {
        return 0.950D; // Strong freighter momentum
    }


    // --- Interaction ---

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, net.minecraft.world.phys.Vec3 location) {
        if (com.lexovian.currentsoftrade.item.NauticalChartItem.tryUseAboard(player, hand, this)) {
            return InteractionResult.SUCCESS;
        }
        InteractionResult customResult = this.tryApplyCustomization(player, hand);
        if (customResult.consumesAction()) {
            return customResult;
        }
        if (player.isSecondaryUseActive() || this.cargoDelivered) {
            return this.interactWithContainerVehicle(player);
        }

        if (this.isPlayerControlled()) {
            if (!this.level().isClientSide()) {
                return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
            }
            return InteractionResult.SUCCESS;
        }

        return this.interactWithContainerVehicle(player);
    }

    // --- Damage & Drops (player-controlled hull damage & Voyage Cargo Insurance handled by TradeBoatEntity.hurt) ---

    @Override
    public int getShipMaxHealth() {
        return 240;
    }

    @Override
    public Item getTradeDropItem() {
        return this.isPlayerControlled() ? CurrentsofTrade.CARGO_BOAT_ITEM.get() : Items.AIR;
    }

    @Override
    public Component getTypeName() {
        return Component.translatable("item.currents_of_trade.cargo_boat");
    }
}
