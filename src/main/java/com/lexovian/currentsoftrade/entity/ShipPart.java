package com.lexovian.currentsoftrade.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Universal multi-part sub-entity representing the walkable wooden deck & hull sections of large ships.
 * Covers the elevated aft Quarterdeck (+1.18m) and Main/Foredeck (+0.82m) seamlessly from stern to bow,
 * carries entities smoothly across waves/turns, and forwards interactions to the parent vessel.
 */
public class ShipPart<T extends Entity> extends PartEntity<T> {

    /** Default spine offsets (medium ships: Trade Ship & Brigantine). */
    public static final double[] DECK_PART_OFFSETS = { -2.10D, -1.00D, 0.55D, 2.15D, 3.55D };
    private static final double[] SLOOP_OFFSETS    = { -1.75D, -0.75D, 0.55D, 1.80D, 2.85D };
    private static final double[] CARGO_OFFSETS    = { -2.45D, -1.15D, 0.60D, 2.35D, 3.85D };
    private static final double[] GALLEON_OFFSETS  = { -2.75D, -1.25D, 0.65D, 2.55D, 4.15D };

    private static double[] getOffsetsForShip(Entity parent) {
        if (parent instanceof GalleonEntity) return GALLEON_OFFSETS;
        if (parent instanceof CargoBoatEntity) return CARGO_OFFSETS;
        if (parent instanceof BrigEntity) return DECK_PART_OFFSETS;
        if (parent instanceof TradeBoatEntity t) {
            if (t.isVoyageShip()) {
                return switch (t.getVoyageShipClass()) {
                    case 2 -> GALLEON_OFFSETS;
                    case 1 -> DECK_PART_OFFSETS;
                    default -> SLOOP_OFFSETS;
                };
            }
            return DECK_PART_OFFSETS;
        }
        if (parent instanceof SloopEntity s && s.isMerchantShip()) return DECK_PART_OFFSETS;
        return SLOOP_OFFSETS;
    }

    private final EntityDimensions dimensions;

    public ShipPart(T parent, float width, float height) {
        super(parent);
        this.dimensions = EntityDimensions.scalable(width, height);
        this.refreshDimensions();
        this.setPos(parent.getX(), parent.getY(), parent.getZ());
        this.xo = parent.getX();
        this.yo = parent.getY();
        this.zo = parent.getZ();
        this.xOld = parent.getX();
        this.yOld = parent.getY();
        this.zOld = parent.getZ();
    }

    @SuppressWarnings("unchecked")
    public static <T extends Entity> ShipPart<T>[] createShipDeckParts(T parent) {
        if (parent instanceof GalleonEntity) {
            return new ShipPart[]{
                    new ShipPart<>(parent, 2.85F, 1.82F), // 0: High Poop Deck & Royal Stern Castle
                    new ShipPart<>(parent, 2.85F, 1.24F), // 1: Quarterdeck Helm
                    new ShipPart<>(parent, 2.95F, 0.84F), // 2: Deep Midship Gun Waist
                    new ShipPart<>(parent, 2.65F, 1.28F), // 3: Elevated Royal Forecastle
                    new ShipPart<>(parent, 1.75F, 1.28F)  // 4: Tapered Beakhead Prow
            };
        }
        if (parent instanceof CargoBoatEntity) {
            return new ShipPart[]{
                    new ShipPart<>(parent, 2.65F, 1.20F), // 0: Aft Poop Cabin
                    new ShipPart<>(parent, 2.70F, 1.20F), // 1: Quarterdeck
                    new ShipPart<>(parent, 2.80F, 0.84F), // 2: Wide Cargo Well
                    new ShipPart<>(parent, 2.45F, 1.05F), // 3: Foredeck
                    new ShipPart<>(parent, 1.60F, 1.05F)  // 4: Heavy Bow Stem
            };
        }
        return new ShipPart[]{
                new ShipPart<>(parent, 2.25F, 1.22F), // 0: Aft Quarterdeck & Stern Helm
                new ShipPart<>(parent, 2.30F, 1.20F), // 1: Forward Quarterdeck & Stairs
                new ShipPart<>(parent, 2.40F, 0.82F), // 2: Main Midship Waist Deck
                new ShipPart<>(parent, 2.15F, 0.86F), // 3: Foredeck
                new ShipPart<>(parent, 1.40F, 0.90F)  // 4: Tapered Bow Stem
        };
    }

    public static void updateShipDeckParts(Entity parent, ShipPart<?>[] parts) {
        double yawRad = Math.toRadians(parent.getYRot());
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);
        double[] offsets = getOffsetsForShip(parent);
        int count = Math.min(parts.length, offsets.length);
        for (int i = 0; i < count; i++) {
            double forward = offsets[i];
            double px = parent.getX() - forward * sin;
            double pz = parent.getZ() + forward * cos;
            parts[i].moveTo(px, parent.getY(), pz);
        }
    }

    /**
     * Keeps players, crew, pets, and items standing cleanly on the wooden deck during wave bobbing,
     * sailing movement, and helm turns without ever clipping through the hull.
     */
    public static void supportDeckEntities(Entity ship, ShipPart<?>[] parts,
                                           double prevX, double prevY, double prevZ, float prevYaw) {
        if (ship.isRemoved()) return;

        AABB searchBox = new AABB(
                ship.getX() - 6.5D, ship.getY() + 0.30D, ship.getZ() - 6.5D,
                ship.getX() + 6.5D, ship.getY() + 4.40D, ship.getZ() + 6.5D
        );
        List<Entity> candidates = ship.level().getEntities(ship, searchBox,
                e -> !(e instanceof ShipPart<?>)
                        && !(e instanceof AbstractBoat)
                        && !e.noPhysics
                        && !ship.isPassengerOfSameVehicle(e));
        if (candidates.isEmpty()) return;

        double shipDx = ship.getX() - prevX;
        double shipDy = ship.getY() - prevY;
        double shipDz = ship.getZ() - prevZ;
        float yawDeltaDeg = Mth.wrapDegrees(ship.getYRot() - prevYaw);
        double yawDeltaRad = Math.toRadians(yawDeltaDeg);
        boolean movedHoriz = (shipDx * shipDx + shipDz * shipDz) > 1.0E-7D || Math.abs(yawDeltaDeg) > 0.001F;
        double cosD = Math.cos(yawDeltaRad);
        double sinD = Math.sin(yawDeltaRad);

        for (Entity entity : candidates) {
            AABB eBox = entity.getBoundingBox();
            double curDeckY = getHighestDeckY(ship, parts, eBox, 0.0D, 0.0D);
            double preDeckY = movedHoriz ? getHighestDeckY(ship, parts, eBox, shipDx, shipDz) : curDeckY;
            double refDeckY = Math.max(curDeckY, preDeckY);
            if (refDeckY < -1.0E7D) continue;

            double minY = eBox.minY;
            double deckFloorTolerance = refDeckY - Math.max(0.0D, shipDy) - 0.46D;
            if (minY < deckFloorTolerance || minY > refDeckY + 0.22D) continue;

            // 1. Carry standing entities horizontally & rotationally with the moving deck
            if (movedHoriz) {
                boolean shouldCarryHoriz = ship.level().isClientSide()
                        ? (entity instanceof Player player && player.isLocalPlayer())
                        : !(entity instanceof Player);
                if (shouldCarryHoriz) {
                    double rotX = 0.0D;
                    double rotZ = 0.0D;
                    if (Math.abs(yawDeltaRad) > 1.0E-5D) {
                        double relX = entity.getX() - prevX;
                        double relZ = entity.getZ() - prevZ;
                        rotX = (relX * cosD - relZ * sinD) - relX;
                        rotZ = (relX * sinD + relZ * cosD) - relZ;
                    }
                    entity.move(MoverType.SELF, new Vec3(shipDx + rotX, 0.0D, shipDz + rotZ));
                }
            }

            // 2. Shulker-style vertical deck anti-clip & wave-trough glue
            AABB postBox = entity.getBoundingBox();
            double finalDeckY = getHighestDeckY(ship, parts, postBox, 0.0D, 0.0D);
            if (finalDeckY < -1.0E7D) continue;

            double newMinY = postBox.minY;
            if (newMinY >= finalDeckY - 0.48D && newMinY < finalDeckY) {
                double lift = finalDeckY - newMinY;
                AABB liftedBox = postBox.move(0.0D, lift, 0.0D);
                if (!ship.level().getBlockCollisions(entity, liftedBox).iterator().hasNext()) {
                    entity.setPos(entity.getX(), entity.getY() + lift, entity.getZ());
                    Vec3 vel = entity.getDeltaMovement();
                    if (vel.y < 0.0D) {
                        entity.setDeltaMovement(vel.x, 0.0D, vel.z);
                    }
                    entity.setOnGround(true);
                    entity.fallDistance = 0.0F;
                }
            } else if (shipDy < -0.002D && shipDy > -0.35D
                    && newMinY > finalDeckY && newMinY <= finalDeckY - shipDy + 0.06D
                    && entity.getDeltaMovement().y <= 0.02D) {
                entity.setPos(entity.getX(), finalDeckY, entity.getZ());
                entity.setOnGround(true);
                entity.fallDistance = 0.0F;
            }
        }
    }

    private static double getHighestDeckY(Entity ship, ShipPart<?>[] parts, AABB entityBox, double shiftX, double shiftZ) {
        double minX = entityBox.minX + 0.04D + shiftX;
        double maxX = entityBox.maxX - 0.04D + shiftX;
        double minZ = entityBox.minZ + 0.04D + shiftZ;
        double maxZ = entityBox.maxZ - 0.04D + shiftZ;
        if (minX >= maxX) {
            double cx = (entityBox.minX + entityBox.maxX) * 0.5D + shiftX;
            minX = cx - 0.05D;
            maxX = cx + 0.05D;
        }
        if (minZ >= maxZ) {
            double cz = (entityBox.minZ + entityBox.maxZ) * 0.5D + shiftZ;
            minZ = cz - 0.05D;
            maxZ = cz + 0.05D;
        }

        double highest = Double.NEGATIVE_INFINITY;
        AABB center = ship.getBoundingBox();
        if (maxX > center.minX && minX < center.maxX && maxZ > center.minZ && minZ < center.maxZ) {
            highest = Math.max(highest, center.maxY);
        }
        for (ShipPart<?> part : parts) {
            AABB pb = part.getBoundingBox();
            if (maxX > pb.minX && minX < pb.maxX && maxZ > pb.minZ && minZ < pb.maxZ) {
                highest = Math.max(highest, pb.maxY);
            }
        }
        return highest;
    }

    @Nullable
    public static Vec3 findDeckDismountLocation(Entity ship, LivingEntity passenger) {
        float yawRad = (float) Math.toRadians(ship.getYRot());
        double sin = Math.sin(yawRad);
        double cos = Math.cos(yawRad);

        double preferredForward = -(passenger.getX() - ship.getX()) * sin + (passenger.getZ() - ship.getZ()) * cos;
        boolean isGalleon = ship instanceof GalleonEntity;
        double qDeckY = isGalleon ? 1.26D : 1.24D;
        double wDeckY = 0.86D;
        double fDeckY = isGalleon ? 1.30D : (ship instanceof CargoBoatEntity ? 1.10D : 0.88D);
        double fSpotFwd = isGalleon ? 3.55D : 2.05D;

        double[][] deckCandidates;
        if (preferredForward < -0.5D) {
            deckCandidates = new double[][]{
                    { -1.85D, 0.0D, qDeckY },
                    { -1.15D, 0.0D, qDeckY },
                    {  0.55D, 0.0D, wDeckY },
                    { fSpotFwd, 0.0D, fDeckY }
            };
        } else if (preferredForward < 2.2D) {
            deckCandidates = new double[][]{
                    {  0.60D, 0.0D, wDeckY },
                    { fSpotFwd, 0.0D, fDeckY },
                    { -1.85D, 0.0D, qDeckY }
            };
        } else {
            deckCandidates = new double[][]{
                    { fSpotFwd, 0.0D, fDeckY },
                    {  0.60D, 0.0D, wDeckY },
                    { -1.85D, 0.0D, qDeckY }
            };
        }

        EntityDimensions standingDims = passenger.getDimensions(Pose.STANDING);
        for (double[] spot : deckCandidates) {
            double wx = ship.getX() - spot[0] * sin + spot[1] * cos;
            double wz = ship.getZ() + spot[0] * cos + spot[1] * sin;
            double wy = ship.getY() + spot[2];
            AABB box = standingDims.makeBoundingBox(wx, wy, wz);
            if (!ship.level().getBlockCollisions(passenger, box).iterator().hasNext()
                    && !ship.level().containsAnyLiquid(box)) {
                return new Vec3(wx, wy, wz);
            }
        }

        double[][] sideOffsets = new double[][]{
                { cos * 2.3D, sin * 2.3D },
                { -cos * 2.3D, -sin * 2.3D },
                { 3.5D * sin, -3.5D * cos },
                { -4.2D * sin, 4.2D * cos }
        };
        for (double[] offset : sideOffsets) {
            double testX = ship.getX() + offset[0];
            double testZ = ship.getZ() + offset[1];
            double testY = ship.getY() + 0.3D;
            BlockPos testPos = BlockPos.containing(testX, testY, testZ);
            if (ship.level().getFluidState(testPos).is(FluidTags.WATER)
                    || ship.level().getBlockState(testPos).isAir()) {
                return new Vec3(testX, testY, testZ);
            }
        }
        return null;
    }

    public void moveTo(double x, double y, double z) {
        this.xo = this.getX();
        this.yo = this.getY();
        this.zo = this.getZ();
        this.xOld = this.getX();
        this.yOld = this.getY();
        this.zOld = this.getZ();
        this.setPos(x, y, z);
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.dimensions;
    }

    @Override
    public boolean canCollideWith(Entity entity) {
        return entity != this.getParent() && !this.getParent().isPassengerOfSameVehicle(entity);
    }

    @Override
    public boolean canBeCollidedWith(@Nullable Entity other) {
        if (this.isRemoved()) return false;
        if (other == this.getParent() || (other != null && this.getParent().isPassengerOfSameVehicle(other))) {
            return false;
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (com.lexovian.currentsoftrade.item.NauticalChartItem.tryUseAboard(player, hand, this.getParent())) {
            return InteractionResult.SUCCESS;
        }
        return this.getParent().interact(player, hand, location);
    }

    @Override
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level, DamageSource source, float amount) {
        return this.getParent().hurtServer(level, source, amount);
    }

    @Override
    public boolean hurtClient(DamageSource source) {
        return this.getParent().hurtClient(source);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    protected void readAdditionalSaveData(net.minecraft.world.level.storage.ValueInput input) {}

    @Override
    protected void addAdditionalSaveData(net.minecraft.world.level.storage.ValueOutput output) {}
}
