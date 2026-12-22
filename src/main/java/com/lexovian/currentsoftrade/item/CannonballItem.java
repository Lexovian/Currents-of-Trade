package com.lexovian.currentsoftrade.item;

import com.lexovian.currentsoftrade.entity.BrigEntity;
import com.lexovian.currentsoftrade.entity.CannonballEntity;
import com.lexovian.currentsoftrade.entity.GalleonEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * Cast-Iron Naval Cannonball — fires a synchronized broadside volley from a Sloop (1 cannon per side),
 * Brig (3 cannons per side), or Galleon (4 heavy cannons per side) toward the side the captain is aiming!
 * Consumes 1 cannonball per cannon barrel fired.
 */
public class CannonballItem extends Item {

    public CannonballItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static SloopEntity findAboardWarship(Player player) {
        Entity vehicle = player.getRootVehicle();
        if (vehicle instanceof SloopEntity s && !s.isCorsairShip() && !s.isMerchantShip()) {
            return s;
        }
        AABB deckCheck = player.getBoundingBox().inflate(5.5D, 3.2D, 5.5D);
        List<SloopEntity> nearby = player.level().getEntitiesOfClass(SloopEntity.class, deckCheck,
                s -> s.isAlive() && !s.isCorsairShip() && !s.isMerchantShip());
        if (!nearby.isEmpty()) {
            return nearby.get(0);
        }
        return null;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SloopEntity warship = findAboardWarship(player);
        if (warship == null) {
            if (!level.isClientSide()) {
                player.sendOverlayMessage(Component.translatable("message.currents_of_trade.cannonball_needs_warship"));
            }
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide() && level instanceof ServerLevel sl) {
            boolean isGalleon = warship instanceof GalleonEntity;
            boolean isBrig = warship instanceof BrigEntity;
            int maxCannons = isGalleon ? 4 : (isBrig ? 3 : 1);
            int shotsToFire = player.getAbilities().instabuild
                    ? maxCannons
                    : Math.min(maxCannons, stack.getCount());
            if (shotsToFire <= 0) {
                return InteractionResult.FAIL;
            }

            float dmg = isGalleon ? 16.0F : (isBrig ? 14.0F : 12.0F);
            float velocity = isGalleon ? 2.40F : (isBrig ? 2.15F : 2.00F);
            int cooldown = isGalleon ? 26 : (isBrig ? 32 : 36);

            double yawRad = Math.toRadians(warship.getYRot());
            double sin = Math.sin(yawRad);
            double cos = Math.cos(yawRad);
            // Forward = (-sin, 0, cos); Starboard (right) = (-cos, 0, -sin); Port (left) = (cos, 0, sin)
            Vec3 fwdVec = new Vec3(-sin, 0.0D, cos);
            Vec3 stbdVec = new Vec3(-cos, 0.0D, -sin);
            Vec3 lookVec = player.getViewVector(1.0F);
            double lookHorizLen = Math.hypot(lookVec.x, lookVec.z);
            Vec3 lookHoriz = lookHorizLen > 1.0E-4D
                    ? new Vec3(lookVec.x / lookHorizLen, 0.0D, lookVec.z / lookHorizLen)
                    : fwdVec;
            double sideDot = lookHoriz.x * stbdVec.x + lookHoriz.z * stbdVec.z;

            boolean fireStarboard;
            Entity autoTarget = null;
            if (Math.abs(sideDot) > 0.15D) {
                fireStarboard = sideDot > 0.0D;
            } else {
                // Looking straight ahead/aft -> auto-pick whichever broadside faces nearest Corsair/enemy!
                autoTarget = findNearestHostile(sl, warship);
                if (autoTarget != null) {
                    Vec3 toTarget = autoTarget.position().subtract(warship.position());
                    fireStarboard = (toTarget.x * stbdVec.x + toTarget.z * stbdVec.z) >= 0.0D;
                } else {
                    fireStarboard = true;
                }
            }

            Vec3 sideVec = fireStarboard ? stbdVec : stbdVec.scale(-1.0D);
            // Wide +-48 degree gunport traverse arc (96 deg firing sector per broadside!) so cannons aim where you look
            Vec3 aimRefHoriz = lookHoriz;
            if (Math.abs(sideDot) <= 0.15D && autoTarget != null) {
                Vec3 toT = autoTarget.position().subtract(warship.position());
                double tLen = Math.hypot(toT.x, toT.z);
                if (tLen > 1.0E-4D) {
                    aimRefHoriz = new Vec3(toT.x / tLen, 0.0D, toT.z / tLen);
                }
            }
            double sideComp = aimRefHoriz.x * sideVec.x + aimRefHoriz.z * sideVec.z;
            double fwdComp  = aimRefHoriz.x * fwdVec.x  + aimRefHoriz.z * fwdVec.z;
            double maxTraverseRad = Math.toRadians(48.0D);
            double traverseAngle = Math.max(-maxTraverseRad, Math.min(maxTraverseRad, Math.atan2(fwdComp, Math.max(0.001D, sideComp))));
            Vec3 fireDir = sideVec.scale(Math.cos(traverseAngle)).add(fwdVec.scale(Math.sin(traverseAngle))).normalize();

            double beamHalf = isGalleon ? 1.98D : (isBrig ? 1.65D : 1.56D);
            double[] forwardOffsets = isGalleon
                    ? new double[]{ 2.72D, 1.67D, 0.62D, -0.44D }
                    : (isBrig ? new double[]{ 2.10D, 0.96D, -0.18D } : new double[]{ 0.39D });

            for (int i = 0; i < shotsToFire; i++) {
                double fwd = forwardOffsets[i];
                double mx = warship.getX() - fwd * sin + sideVec.x * beamHalf;
                double my = warship.getY() + (isGalleon ? 1.18D : (isBrig ? 1.04D : 1.12D));
                double mz = warship.getZ() + fwd * cos + sideVec.z * beamHalf;

                CannonballEntity ball = new CannonballEntity(sl, player, warship.getId(), dmg);
                ball.setPos(mx, my, mz);
                double spreadX = (sl.getRandom().nextDouble() - 0.5D) * 0.06D;
                double spreadZ = (sl.getRandom().nextDouble() - 0.5D) * 0.06D;
                double pitchLift = Math.max(0.04D, Math.min(0.52D, lookVec.y * 0.75D + 0.18D));
                ball.shoot(fireDir.x + spreadX, pitchLift, fireDir.z + spreadZ, velocity, 1.8F);
                sl.addFreshEntity(ball);

                sl.sendParticles(ParticleTypes.FLAME, mx, my, mz, 5, 0.18, 0.15, 0.18, 0.06);
                sl.sendParticles(ParticleTypes.LARGE_SMOKE, mx, my + 0.1, mz, 7, 0.25, 0.2, 0.25, 0.05);
                sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, mx, my + 0.2, mz, 3, 0.2, 0.15, 0.2, 0.02);
            }

            sl.playSound(null, warship.getX(), warship.getY() + 1.0, warship.getZ(),
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, isGalleon ? 1.4F : (isBrig ? 1.25F : 1.05F),
                    isGalleon ? 0.62F : (isBrig ? 0.72F : 0.86F));
            sl.playSound(null, warship.getX(), warship.getY() + 1.0, warship.getZ(),
                    SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.0F, isBrig || isGalleon ? 0.68F : 0.82F);

            if (!player.getAbilities().instabuild) {
                stack.shrink(shotsToFire);
            }
            player.getCooldowns().addCooldown(stack, cooldown);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResult.SUCCESS;
    }

    @Nullable
    private static Entity findNearestHostile(ServerLevel sl, SloopEntity ship) {
        AABB scan = ship.getBoundingBox().inflate(42.0D, 12.0D, 42.0D);
        Entity nearest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Entity e : sl.getEntities(ship, scan, ent -> ent.isAlive()
                && ((ent instanceof SloopEntity s && s.isCorsairShip()) || ent instanceof Enemy))) {
            double d = e.distanceToSqr(ship);
            if (d < bestDistSq) {
                bestDistSq = d;
                nearest = e;
            }
        }
        return nearest;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag flag) {
        tooltipComponents.accept(Component.translatable("tooltip.currents_of_trade.cannonball.use"));
        super.appendHoverText(stack, context, display, tooltipComponents, flag);
    }
}
