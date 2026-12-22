package com.lexovian.currentsoftrade.entity;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Grand 3-Masted Royal Flagship Galleon (v1.1.0)
 * - 7 seats (1 Captain + 6 crew/animals across waist & forecastle)
 * - 54 cargo slots (double chest Royal Hold)
 * - 140 HP heavy flagship hull (-50% base incoming damage)
 * - Heavy Rapid-Fire Twin Swivel Harpoon Battery (28-tick cadence, 18m range)
 */
public class GalleonEntity extends SloopEntity {

    public static final int GALLEON_CARGO_SLOTS = 54;

    public GalleonEntity(EntityType<? extends Boat> entityType, Level level) {
        super(entityType, level);
    }

    public GalleonEntity(Level level, double x, double y, double z) {
        super(CurrentsofTrade.GALLEON.get(), level, x, y, z);
    }

    @Override
    public int getContainerSize() {
        return GALLEON_CARGO_SLOTS;
    }

    @Override
    public int getShipMaxHealth() {
        return 420;
    }

    @Override
    protected float getBaseDamageMultiplier() {
        return 1.0F;
    }

    @Override
    protected double getBowLanternForwardOffset() {
        return 7.22D;
    }

    @Override
    protected double getBowLanternYOffset() {
        return 2.42D;
    }

    @Override
    public Component getTypeName() {
        return Component.translatable("entity.currents_of_trade.galleon");
    }

    @Override
    protected float getTurnDamping() {
        return 0.055F; // Colossal 3-deck flagship turning circle
    }

    @Override
    protected double getBaseMaxSpeed() {
        return 0.30D; // Steady heavy flagship (~6.0 blocks/s)
    }

    @Override
    protected double getAccelerationScale() {
        return 0.42D; // Deliberate, weighty warship buildup
    }

    @Override
    protected double getWaterInertia() {
        return 0.962D; // Massive flagship momentum & glide
    }

    @Override
    protected int getMaxPassengers() {
        return 7;
    }

    @Override
    protected float[] getCaptainSeatOffset() {
        return new float[]{ 1.04F, -1.84F };
    }

    @Override
    protected float[] getCrewSeatOffset(int nonCaptainIndex) {
        return switch (nonCaptainIndex) {
            case 0 -> new float[]{ -1.00F, 0.84F, 0.12F }; // Aft port crew bench
            case 1 -> new float[]{  1.00F, 0.84F, 0.12F }; // Aft starboard crew bench
            case 2 -> new float[]{ -1.00F, 0.84F, 1.50F }; // Fore port crew bench
            case 3 -> new float[]{  1.00F, 0.84F, 1.50F }; // Fore starboard crew bench
            case 4 -> new float[]{ -0.64F, 1.16F, 3.90F }; // Forecastle port lookout
            default -> new float[]{  0.64F, 1.16F, 3.90F }; // Forecastle starboard lookout
        };
    }

    @Override
    public Item getDropItem() {
        return (this.isMerchantShip() || this.isCorsairShip()) ? Items.AIR : CurrentsofTrade.GALLEON_ITEM.get();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return new AABB(
                this.getX() - 14.0, this.getY() - 3.0, this.getZ() - 14.0,
                this.getX() + 14.0, this.getY() + 26.0, this.getZ() + 14.0
        );
    }
}
