package com.lexovian.currentsoftrade.entity;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Heavy cast-iron Naval Cannonball fired from player & Corsair Brig/Galleon broadside batteries.
 * Deals safe non-griefing AoE splash damage and anti-hull impact without breaking blocks.
 */
public class CannonballEntity extends ThrowableItemProjectile {

    private int sourceShipId = -1;
    private float impactDamage = 14.0F;
    private boolean hostile = false;
    private int lifeTicks = 0;

    public CannonballEntity(EntityType<? extends CannonballEntity> type, Level level) {
        super(type, level);
    }

    public CannonballEntity(Level level, LivingEntity shooter, int sourceShipId, float impactDamage) {
        this(level, shooter, sourceShipId, impactDamage, false);
    }

    public CannonballEntity(Level level, @Nullable LivingEntity shooter, int sourceShipId, float impactDamage, boolean hostile) {
        super(CurrentsofTrade.CANNONBALL.get(), level);
        if (shooter != null) {
            this.setOwner(shooter);
        }
        this.sourceShipId = sourceShipId;
        this.impactDamage = impactDamage;
        this.hostile = hostile;
    }

    @Override
    protected Item getDefaultItem() {
        return CurrentsofTrade.CANNONBALL_ITEM.get();
    }

    @Override
    protected double getDefaultGravity() {
        return 0.042D;
    }

    @Override
    public void tick() {
        super.tick();
        this.lifeTicks++;
        if (this.level().isClientSide()) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 0.0, 0.01, 0.0);
        } else {
            if (this.lifeTicks > 120) {
                this.discard();
                return;
            }
            if (this.lifeTicks > 3 && this.level().getFluidState(this.blockPosition()).is(FluidTags.WATER)) {
                this.detonateAtImpact(true, -1);
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        if (!super.canHitEntity(target)) return false;
        if (target.getId() == this.sourceShipId) return false;
        if (target instanceof ShipPart<?> part && part.getParent().getId() == this.sourceShipId) return false;
        if (this.hostile) {
            if (target instanceof SloopEntity s && s.isCorsairShip()) return false;
            if (target instanceof ShipPart<?> part && part.getParent() instanceof SloopEntity s && s.isCorsairShip()) return false;
            if (target instanceof Enemy) return false;
        }
        Entity owner = this.getOwner();
        if (owner != null && (target == owner || target.getVehicle() != null && target.getVehicle().getId() == this.sourceShipId)) {
            return false;
        }
        return true;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel sl) {
            Entity hit = result.getEntity();
            if (hit instanceof ShipPart<?> part) {
                hit = part.getParent();
            }
            int directHitId = hit.getId();
            if (this.hostile) {
                if (hit instanceof SloopEntity ship && !ship.isCorsairShip() && !ship.isMerchantShip()) {
                    ship.hurtServer(sl, this.damageSources().thrown(this, this.getOwner()), this.impactDamage);
                } else if (hit instanceof AbstractBoat boat && !(boat instanceof SloopEntity)) {
                    boat.hurtServer(sl, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.90F);
                } else if (hit instanceof LivingEntity living && this.canDamageLiving(living)) {
                    living.hurtServer(sl, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.65F);
                    Vec3 push = this.getDeltaMovement().normalize().scale(0.55D);
                    living.push(push.x, 0.30D, push.z);
                }
            } else {
                if (hit instanceof SloopEntity ship && ship.isCorsairShip()) {
                    ship.hurtServer(sl, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 1.50F);
                } else if (hit instanceof LivingEntity living && this.canDamageLiving(living)) {
                    living.hurtServer(sl, this.damageSources().thrown(this, this.getOwner()), this.impactDamage);
                    Vec3 push = this.getDeltaMovement().normalize().scale(0.65D);
                    living.push(push.x, 0.35D, push.z);
                }
            }
            this.detonateAtImpact(false, directHitId);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) {
            this.detonateAtImpact(false, -1);
        }
    }

    private boolean canDamageLiving(LivingEntity living) {
        Entity owner = this.getOwner();
        if (living == owner) return false;
        if (living.getVehicle() != null && living.getVehicle().getId() == this.sourceShipId) return false;
        if (living instanceof AbstractVillager) return false;
        if (living instanceof TamableAnimal tame && tame.isTame()) return false;
        if (this.hostile) {
            if (living instanceof Enemy) return false;
            if (living instanceof Player p && (p.isCreative() || p.isSpectator())) return false;
            return true;
        }
        if (living instanceof Player p && owner instanceof Player
                && this.level() instanceof ServerLevel _pvpSl && !_pvpSl.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.PVP)) {
            return false;
        }
        return true;
    }

    private void detonateAtImpact(boolean waterSplash, int directHitId) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            this.discard();
            return;
        }
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();

        SoundSource src = this.hostile ? SoundSource.HOSTILE : SoundSource.PLAYERS;
        if (waterSplash) {
            serverLevel.playSound(null, x, y, z, SoundEvents.GENERIC_SPLASH, src, 1.3F, 0.72F);
            serverLevel.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), src, 0.55F, 1.15F);
            serverLevel.sendParticles(ParticleTypes.SPLASH, x, y + 0.35, z, 28, 0.9, 1.2, 0.9, 0.18);
            serverLevel.sendParticles(ParticleTypes.CLOUD, x, y + 0.85, z, 10, 0.45, 0.8, 0.45, 0.06);
        } else {
            serverLevel.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), src, 1.1F, 0.88F);
            serverLevel.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.25, z, 2, 0.4, 0.4, 0.4, 0.02);
            serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.35, z, 12, 0.65, 0.45, 0.65, 0.04);
            serverLevel.sendParticles(ParticleTypes.FLAME, x, y + 0.2, z, 8, 0.4, 0.3, 0.4, 0.06);
        }

        // Safe non-griefing AoE blast against valid naval targets (skip directHitId so a single ball never double-hits!)
        AABB blastBox = new AABB(x - 3.4D, y - 2.6D, z - 3.4D, x + 3.4D, y + 2.8D, z + 3.4D);
        List<Entity> nearby = serverLevel.getEntities(this, blastBox);
        for (Entity e : nearby) {
            if (e.getId() == this.sourceShipId || e.getId() == directHitId) continue;
            if (this.hostile) {
                if (e instanceof SloopEntity ship && !ship.isCorsairShip() && !ship.isMerchantShip()) {
                    ship.hurtServer(serverLevel, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.55F);
                } else if (e instanceof AbstractBoat boat && !(boat instanceof SloopEntity)) {
                    boat.hurtServer(serverLevel, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.45F);
                } else if (e instanceof LivingEntity living && this.canDamageLiving(living)) {
                    double dist = Math.max(0.5D, living.distanceTo(this));
                    float falloff = (float) Math.max(0.45D, 1.0D - (dist / 4.2D));
                    living.hurtServer(serverLevel, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.50F * falloff);
                    Vec3 away = living.position().subtract(x, y, z).normalize().scale(0.48D * falloff);
                    living.push(away.x, 0.28D * falloff, away.z);
                }
            } else {
                if (e instanceof SloopEntity ship && ship.isCorsairShip()) {
                    ship.hurtServer(serverLevel, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.70F);
                } else if (e instanceof LivingEntity living && this.canDamageLiving(living)) {
                    double dist = Math.max(0.5D, living.distanceTo(this));
                    float falloff = (float) Math.max(0.45D, 1.0D - (dist / 4.2D));
                    living.hurtServer(serverLevel, this.damageSources().thrown(this, this.getOwner()), this.impactDamage * 0.75F * falloff);
                    Vec3 away = living.position().subtract(x, y, z).normalize().scale(0.55D * falloff);
                    living.push(away.x, 0.32D * falloff, away.z);
                }
            }
        }

        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("SourceShipId", this.sourceShipId);
        output.putFloat("ImpactDamage", this.impactDamage);
        output.putBoolean("Hostile", this.hostile);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.sourceShipId = input.getIntOr("SourceShipId", -1);
        this.impactDamage = input.getFloatOr("ImpactDamage", 14.0F);
        this.hostile = input.getBooleanOr("Hostile", false);
    }
}
