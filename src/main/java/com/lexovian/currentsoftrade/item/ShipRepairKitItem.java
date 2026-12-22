package com.lexovian.currentsoftrade.item;


import net.minecraft.world.level.Level;
import com.lexovian.currentsoftrade.entity.CargoBoatEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import java.util.List;

/**
 * Maritime Ship Repair Kit — right-click a Sloop, Cargo Ship, or Trade Boat on the water
 * to patch hull damage immediately and apply 5 minutes of tarred hull reinforcement (-40% hull damage).
 */
public class ShipRepairKitItem extends Item {

    public static final int CAULK_DURATION_TICKS = 6000; // 5 minutes

    public ShipRepairKitItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    public static boolean tryRepairShip(Player player, net.minecraft.world.entity.vehicle.Boat ship, ItemStack stack) {
        if (player == null || ship == null || !(stack.getItem() instanceof ShipRepairKitItem)) {
            return false;
        }
        if (ship.level().isClientSide) {
            return true;
        }
        if (!(ship.level() instanceof ServerLevel sl)) {
            return true;
        }

        float dmg = ship.getDamage();
        int existingCaulk = 0;
        if (ship instanceof SloopEntity sloop) existingCaulk = sloop.getCaulkedTicks();
        else if (ship instanceof CargoBoatEntity cargo) existingCaulk = cargo.getCaulkedTicks();

        boolean needsPatch = dmg > 0.01F;
        boolean needsCaulk = existingCaulk < 1200; // allow re-caulking when under 1 min remaining

        if (!needsPatch && !needsCaulk) {
            player.displayClientMessage(Component.translatable("message.currents_of_trade.ship_already_repaired"), true);
            return true;
        }

        ship.setDamage(0.0F);
        ship.setHurtTime(0);
        if (ship instanceof SloopEntity sloop) sloop.applyHullCaulking(CAULK_DURATION_TICKS);
        else if (ship instanceof CargoBoatEntity cargo) cargo.applyHullCaulking(CAULK_DURATION_TICKS);

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        sl.playSound(null, ship.getX(), ship.getY() + 0.5, ship.getZ(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 1.0F, 0.9F);
        sl.playSound(null, ship.getX(), ship.getY() + 0.5, ship.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.55F, 1.35F);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, ship.getX(), ship.getY() + 0.9, ship.getZ(), 14, 1.2, 0.5, 1.2, 0.04);
        sl.sendParticles(ParticleTypes.WAX_ON, ship.getX(), ship.getY() + 0.6, ship.getZ(), 10, 1.1, 0.4, 1.1, 0.02);

        player.displayClientMessage(Component.translatable("message.currents_of_trade.ship_repaired"), true);
        return true;
    }

    public static boolean tryRepairTradeBoat(Player player, TradeBoatEntity boat, ItemStack stack) {
        if (player == null || boat == null || !(stack.getItem() instanceof ShipRepairKitItem)) {
            return false;
        }
        if (boat.level().isClientSide) {
            return true;
        }
        if (!(boat.level() instanceof ServerLevel sl)) {
            return true;
        }
        boolean healed = boat.healShipHull(100.0F);
        boolean needsDamagePatch = boat.getDamage() > 0.01F;
        boolean needsCaulk = boat.getCaulkedTicks() < 1200;
        if (!healed && !needsDamagePatch && !needsCaulk) {
            player.displayClientMessage(Component.translatable("message.currents_of_trade.ship_already_repaired"), true);
            return true;
        }
        boat.setDamage(0.0F);
        boat.setHurtTime(0);
        boat.applyHullCaulking(CAULK_DURATION_TICKS);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        sl.playSound(null, boat.getX(), boat.getY() + 0.5, boat.getZ(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 1.0F, 0.9F);
        sl.playSound(null, boat.getX(), boat.getY() + 0.5, boat.getZ(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.55F, 1.35F);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, boat.getX(), boat.getY() + 0.9, boat.getZ(), 14, 1.2, 0.5, 1.2, 0.04);
        sl.sendParticles(ParticleTypes.WAX_ON, boat.getX(), boat.getY() + 0.6, boat.getZ(), 10, 1.1, 0.4, 1.1, 0.02);
        player.displayClientMessage(Component.translatable("message.currents_of_trade.ship_repaired"), true);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.ship_repair_kit.use"));
        super.appendHoverText(stack, level, tooltipComponents, tooltipFlag);
    }
}
