package com.lexovian.currentsoftrade.item;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.fish.WaterAnimal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.function.Consumer;

/**
 * Brass Swivel Harpoon — bow-mounted shipwright defensive turret upgrade.
 *
 * <p>Right-click a Sloop, Cargo Boat, or Trade Ship to mount on the foredeck (remove with Shears).
 * Automatically fires brass harpoon bolts at nearby Drowned, Guardians, and aquatic monsters,
 * while gently clearing obstructing squids away from the ship's bow.
 */
public class SwivelHarpoonItem extends Item {

    public static final double HARPOON_RANGE = 14.0D;
    public static final float HARPOON_DAMAGE = 10.0F;
    public static final int FIRE_INTERVAL_TICKS = 68;

    public static final TagKey<EntityType<?>> HARPOON_TARGETS =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "harpoon_targets"));
    public static final TagKey<EntityType<?>> HARPOON_IGNORED =
            TagKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "harpoon_ignored"));

    public SwivelHarpoonItem(Properties properties) {
        super(properties);
    }

    /**
     * Runs server-side bow defense for any ship equipped with a Brass Swivel Harpoon.
     */
    public static void tickShipHarpoonDefense(AbstractBoat ship) {
        if (ship == null || ship.level().isClientSide() || !ship.isAlive()) return;
        if (!(ship.level() instanceof ServerLevel serverLevel)) return;

        // 1. Every 10 ticks: gently clear peaceful squids/water animals directly blocking the bow path (non-lethal)
        if (ship.tickCount % 10 == 0) {
            float yawRad = ship.getYRot() * Mth.DEG_TO_RAD;
            double bowX = ship.getX() - Mth.sin(yawRad) * 2.8D;
            double bowZ = ship.getZ() + Mth.cos(yawRad) * 2.8D;
            AABB bowClearBox = new AABB(bowX - 2.6, ship.getY() - 1.5, bowZ - 2.6, bowX + 2.6, ship.getY() + 1.5, bowZ + 2.6);
            List<WaterAnimal> squids = serverLevel.getEntitiesOfClass(WaterAnimal.class, bowClearBox,
                    a -> a.isAlive() && !a.is(HARPOON_TARGETS));
            for (WaterAnimal animal : squids) {
                Vec3 away = animal.position().subtract(ship.position());
                Vec3 horiz = new Vec3(away.x, 0.0, away.z);
                if (horiz.lengthSqr() < 1.0E-4) {
                    horiz = new Vec3(-Mth.sin(yawRad), 0.0, Mth.cos(yawRad));
                }
                horiz = horiz.normalize().scale(0.65D);
                animal.setDeltaMovement(animal.getDeltaMovement().add(horiz.x, -0.08D, horiz.z));
                animal.needsSync = true;
            }
        }

        // 2. Naval combat fire rate, range & damage scale on Brig & Galleon warships
        int fireInterval = FIRE_INTERVAL_TICKS;
        double range = HARPOON_RANGE;
        if (ship instanceof com.lexovian.currentsoftrade.entity.GalleonEntity) {
            fireInterval = 44;
            range = 18.0D;
        } else if (ship instanceof com.lexovian.currentsoftrade.entity.BrigEntity) {
            fireInterval = 54;
            range = 16.0D;
        }
        if (ship.tickCount % fireInterval != 0) return;

        AABB searchBox = ship.getBoundingBox().inflate(range, 7.0D, range);
        List<LivingEntity> threats = serverLevel.getEntitiesOfClass(LivingEntity.class, searchBox, e ->
                e.isAlive()
                        && !e.isSpectator()
                        && !(e instanceof Player)
                        && !ship.hasPassenger(e)
                        && !e.is(HARPOON_IGNORED)
                        && (e.is(HARPOON_TARGETS)
                                || (e instanceof Monster && (e.isInWater()
                                        || (e.getVehicle() instanceof com.lexovian.currentsoftrade.entity.SloopEntity s && s.isCorsairShip()))))
        );
        if (threats.isEmpty()) return;

        // Compute bow turret muzzle position in world space matched per ship class
        float yawRad = ship.getYRot() * Mth.DEG_TO_RAD;
        double turretFwd = (ship instanceof com.lexovian.currentsoftrade.entity.GalleonEntity) ? 4.20D
                : (ship instanceof com.lexovian.currentsoftrade.entity.CargoBoatEntity) ? 4.08D
                : (ship instanceof com.lexovian.currentsoftrade.entity.BrigEntity || ship instanceof com.lexovian.currentsoftrade.entity.TradeBoatEntity) ? 3.78D
                : 3.03D;
        double turretY = (ship instanceof com.lexovian.currentsoftrade.entity.GalleonEntity) ? 2.35D
                : (ship instanceof com.lexovian.currentsoftrade.entity.CargoBoatEntity) ? 2.10D
                : (ship instanceof com.lexovian.currentsoftrade.entity.BrigEntity || ship instanceof com.lexovian.currentsoftrade.entity.TradeBoatEntity) ? 2.02D
                : 1.80D;
        double muzzleX = ship.getX() - Mth.sin(yawRad) * turretFwd;
        double muzzleY = ship.getY() + turretY;
        double muzzleZ = ship.getZ() + Mth.cos(yawRad) * turretFwd;
        Vec3 muzzlePos = new Vec3(muzzleX, muzzleY, muzzleZ);

        LivingEntity nearest = null;
        double nearestDistSq = Double.MAX_VALUE;
        for (LivingEntity m : threats) {
            double d = m.distanceToSqr(ship);
            if (d < nearestDistSq && serverLevel.clip(new ClipContext(
                    muzzlePos, m.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ship
            )).getType() == HitResult.Type.MISS) {
                nearestDistSq = d;
                nearest = m;
            }
        }
        if (nearest == null) return;

        double targetX = nearest.getX();
        double targetY = nearest.getY(0.6D);
        double targetZ = nearest.getZ();

        // Damage & strong knockback away from hull
        Player captain = (ship.getControllingPassenger() instanceof Player p) ? p : null;
        var dmgSource = captain != null
                ? serverLevel.damageSources().playerAttack(captain)
                : serverLevel.damageSources().trident(ship, ship);

        nearest.hurtServer(serverLevel, dmgSource, HARPOON_DAMAGE);
        if (captain instanceof ServerPlayer sp && sp.level().getServer() != null) {
            var adv = sp.level().getServer().getAdvancements().get(
                    Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "monster_hunter_of_the_deep"));
            if (adv != null) {
                for (String c : adv.value().criteria().keySet()) {
                    sp.getAdvancements().award(adv, c);
                }
            }
        }
        Vec3 knockDir = new Vec3(targetX - ship.getX(), 0.2D, targetZ - ship.getZ()).normalize().scale(1.15D);
        nearest.setDeltaMovement(nearest.getDeltaMovement().add(knockDir));
        nearest.needsSync = true;

        // Crisp harpoon bolt particle trail & audio feedback
        serverLevel.playSound(null, muzzleX, muzzleY, muzzleZ, CurrentsofTrade.HARPOON_FIRE_SOUND.get(), SoundSource.PLAYERS, 0.95F, 0.80F);
        serverLevel.playSound(null, targetX, targetY, targetZ, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.85F, 1.1F);

        int steps = 10;
        for (int i = 1; i <= steps; i++) {
            double t = i / (double) steps;
            double px = Mth.lerp(t, muzzleX, targetX);
            double py = Mth.lerp(t, muzzleY, targetY);
            double pz = Mth.lerp(t, muzzleZ, targetZ);
            serverLevel.sendParticles(ParticleTypes.CRIT, px, py, pz, 1, 0.02, 0.02, 0.02, 0.0);
            if (i % 2 == 0) {
                serverLevel.sendParticles(ParticleTypes.BUBBLE, px, py, pz, 1, 0.04, 0.04, 0.04, 0.02);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.accept(Component.translatable("tooltip.currents_of_trade.swivel_harpoon.desc"));
        tooltipComponents.accept(Component.translatable("tooltip.currents_of_trade.swivel_harpoon.mount"));
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);
    }
}
