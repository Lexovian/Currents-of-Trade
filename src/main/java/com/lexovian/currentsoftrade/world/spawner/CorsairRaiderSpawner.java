package com.lexovian.currentsoftrade.world.spawner;

import com.lexovian.currentsoftrade.Config;
import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.entity.BrigEntity;
import com.lexovian.currentsoftrade.entity.GalleonEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.world.harbor.GuildReputationData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Spawns hostile Corsair Raider ships (Sloop, Brig, and rare Dreadnought Galleon) in open ocean biomes.
 * Respects Peaceful difficulty and Config.ENABLE_CORSAIR_RAIDS.
 */
public class CorsairRaiderSpawner {

    public enum CorsairTier {
        SLOOP, BRIG, GALLEON
    }

    private static int tickCounter = 0;

    public static void serverTick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (Config.ENABLE_CORSAIR_RAIDS != null && !Config.ENABLE_CORSAIR_RAIDS.get()) return;
        if (level.players().isEmpty()) return;

        int interval = (Config.CORSAIR_SPAWN_INTERVAL != null) ? Config.CORSAIR_SPAWN_INTERVAL.get() : 6000;
        if (tickCounter < interval) {
            tickCounter++;
            return;
        }
        // Once the cooldown is ready, check every 200 ticks (10s) until an ocean player is found.
        if (level.getGameTime() % 200L != 0L) return;

        List<ServerPlayer> oceanPlayers = level.players().stream()
                .filter(p -> !p.isSpectator() && !p.isCreative() && level.getBiome(p.blockPosition()).is(BiomeTags.IS_OCEAN))
                .toList();
        if (oceanPlayers.isEmpty()) return;

        RandomSource rng = level.getRandom();
        ServerPlayer target = oceanPlayers.get(rng.nextInt(oceanPlayers.size()));
        double cargoHeat = com.lexovian.currentsoftrade.world.market.PortExchangeCatalog.computeCargoHeatBonus(target);
        if (rng.nextDouble() > Math.min(0.92D, 0.65D + cargoHeat)) {
            // Brief 30s retry delay instead of wiping the entire raid cooldown
            tickCounter = Math.max(0, interval - 600);
            return;
        }

        AABB area = target.getBoundingBox().inflate(160.0D);
        if (!level.getEntitiesOfClass(SloopEntity.class, area, SloopEntity::isCorsairShip).isEmpty()) {
            tickCounter = Math.max(0, interval - 600);
            return;
        }

        for (int attempt = 0; attempt < 18; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0D;
            double dist = 44.0D + rng.nextDouble() * 38.0D;
            int x = (int) Math.floor(target.getX() + Math.cos(angle) * dist);
            int z = (int) Math.floor(target.getZ() + Math.sin(angle) * dist);
            BlockPos col = new BlockPos(x, target.getBlockY(), z);
            if (!level.isLoaded(col)) continue;

            int surfaceY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockPos pos = new BlockPos(x, surfaceY, z);
            BlockPos waterPos = pos.below();
            if (!level.getBiome(pos).is(BiomeTags.IS_OCEAN)) continue;
            if (!level.getBlockState(pos).isAir() || !level.canSeeSky(pos)) continue;
            if (!level.getFluidState(waterPos).is(FluidTags.WATER) || !level.getFluidState(waterPos.below()).is(FluidTags.WATER)) continue;

            boolean playerInGalleon = target.getRootVehicle() instanceof GalleonEntity;
            boolean playerInBrig = target.getRootVehicle() instanceof BrigEntity;
            int rep = GuildReputationData.get(level).getReputation(target.getUUID());

            CorsairTier tier;
            double roll = rng.nextDouble();
            if (playerInGalleon || rep >= 150) {
                tier = roll < 0.22D ? CorsairTier.GALLEON : (roll < 0.72D ? CorsairTier.BRIG : CorsairTier.SLOOP);
            } else if (playerInBrig) {
                tier = roll < 0.12D ? CorsairTier.GALLEON : (roll < 0.65D ? CorsairTier.BRIG : CorsairTier.SLOOP);
            } else {
                tier = roll < 0.30D ? CorsairTier.BRIG : CorsairTier.SLOOP;
            }
            float yaw = (float) (Math.atan2(target.getZ() - z, target.getX() - x) * (180.0D / Math.PI)) - 90.0F;
            if (spawnCorsairShip(level, waterPos, yaw, tier, target) != null) {
                tickCounter = 0;
                return;
            }
        }
        // Failed to find valid open-water tile this check; retry in 30s
        tickCounter = Math.max(0, interval - 600);
    }

    @Nullable
    public static SloopEntity spawnCorsairShip(ServerLevel level, BlockPos waterPos, float yaw, CorsairTier tier, @Nullable ServerPlayer announceTarget) {
        double sx = waterPos.getX() + 0.5D;
        double sy = waterPos.getY() + 0.45D;
        double sz = waterPos.getZ() + 0.5D;

        SloopEntity raiderShip = switch (tier) {
            case GALLEON -> new GalleonEntity(level, sx, sy, sz);
            case BRIG -> new BrigEntity(level, sx, sy, sz);
            case SLOOP -> new SloopEntity(level, sx, sy, sz);
        };
        raiderShip.snapTo(sx, sy, sz, yaw, 0.0F);
        raiderShip.setCorsairShip(true);
        raiderShip.setSailColor(DyeColor.BLACK.getId());
        raiderShip.setBannerStack(new ItemStack(Items.RED_BANNER));
        if (tier == CorsairTier.GALLEON) {
            raiderShip.setCopperHull(true);
        }
        String nameKey = switch (tier) {
            case GALLEON -> "entity.currents_of_trade.corsair_galleon";
            case BRIG -> "entity.currents_of_trade.corsair_brig";
            case SLOOP -> "entity.currents_of_trade.corsair_sloop";
        };
        raiderShip.setCustomName(Component.translatable(nameKey));
        raiderShip.setCustomNameVisible(true);

        if (!level.addFreshEntity(raiderShip)) {
            return null;
        }

        int x = waterPos.getX();
        int z = waterPos.getZ();
        switch (tier) {
            case GALLEON -> { // Full 7/7 crew (1 Armored Admiral at helm + 1 Boarder + 5 Pillager archers)
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 3); // Armored Vindicator Admiral (helm)
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 2); // Vindicator Boarder
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 1); // Pillager Gunner
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 1); // Pillager Gunner
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 1); // Pillager Gunner
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 0); // Pillager Deckhand
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 0); // Pillager Deckhand
            }
            case BRIG -> { // Full 5/5 crew (1 Vindicator Captain at helm + 4 Pillager archers)
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 2); // Vindicator Captain (helm)
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 1); // Pillager Gunner
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 1); // Pillager Gunner
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 0); // Pillager Deckhand
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 0); // Pillager Deckhand
            }
            case SLOOP -> { // Full 3/3 crew (1 Pillager Captain at helm + 2 Pillager Deckhands)
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 1); // Pillager Captain (helm)
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 0); // Pillager Deckhand
                spawnCrewMember(level, raiderShip, x, waterPos, z, yaw, 0); // Pillager Deckhand
            }
        }

        if (announceTarget != null) {
            float hornPitch = switch (tier) {
                case GALLEON -> 0.46F;
                case BRIG -> 0.58F;
                case SLOOP -> 0.72F;
            };
            String msgKey = switch (tier) {
                case GALLEON -> "message.currents_of_trade.corsair_galleon_sighted";
                case BRIG -> "message.currents_of_trade.corsair_brig_sighted";
                case SLOOP -> "message.currents_of_trade.corsair_sighted";
            };
            level.playSound(null, announceTarget.blockPosition(), CurrentsofTrade.SHIP_HORN_SOUND.get(), SoundSource.HOSTILE, 1.1F, hornPitch);
            net.minecraft.network.chat.MutableComponent warnMsg = Component.translatable(msgKey)
                    .withStyle(tier == CorsairTier.GALLEON
                            ? new net.minecraft.ChatFormatting[]{net.minecraft.ChatFormatting.RED, net.minecraft.ChatFormatting.BOLD}
                            : new net.minecraft.ChatFormatting[]{net.minecraft.ChatFormatting.RED});
            announceTarget.sendOverlayMessage(warnMsg);
        }
        return raiderShip;
    }

    /** role: 0 = Pillager Deckhand, 1 = Pillager Gunner/Captain, 2 = Vindicator Captain/Boarder, 3 = Armored Vindicator Admiral */
    private static void spawnCrewMember(ServerLevel level, SloopEntity sloop, int x, BlockPos waterPos, int z, float yaw, int role) {
        Mob raider;
        if (role == 3) {
            Vindicator admiral = EntityType.VINDICATOR.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (admiral == null) return;
            admiral.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            admiral.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CHAINMAIL_HELMET));
            admiral.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            admiral.setDropChance(EquipmentSlot.HEAD, 0.0F);
            admiral.setDropChance(EquipmentSlot.CHEST, 0.0F);
            admiral.setCustomName(Component.translatable("entity.currents_of_trade.corsair_admiral"));
            raider = admiral;
        } else if (role == 2) {
            Vindicator vindicator = EntityType.VINDICATOR.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (vindicator == null) return;
            vindicator.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
            vindicator.setCustomName(Component.translatable("entity.currents_of_trade.corsair_captain"));
            raider = vindicator;
        } else if (role == 1) {
            Pillager pillager = EntityType.PILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (pillager == null) return;
            pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            pillager.setCustomName(Component.translatable("entity.currents_of_trade.corsair_captain"));
            raider = pillager;
        } else {
            Pillager deckhand = EntityType.PILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (deckhand == null) return;
            deckhand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            deckhand.setCustomName(Component.translatable("entity.currents_of_trade.corsair_deckhand"));
            raider = deckhand;
        }
        raider.snapTo(x + 0.5D, waterPos.getY() + 0.9D, z + 0.5D, yaw, 0.0F);
        raider.setPersistenceRequired();
        if (level.addFreshEntity(raider)) {
            raider.startRiding(sloop, true, true);
        }
    }

    /**
     * Drops Corsair Spoils and awards Guild Reputation + advancement when a Corsair Sloop, Brig, or Dreadnought Galleon is sunk.
     */
    public static void dropCorsairSpoils(ServerLevel level, SloopEntity sloop, @Nullable ServerPlayer victor) {
        RandomSource rng = level.getRandom();
        boolean isGalleon = sloop instanceof GalleonEntity;
        boolean isBrig = sloop instanceof BrigEntity;
        int doubloonAmt = isGalleon ? (28 + rng.nextInt(17)) : (isBrig ? (16 + rng.nextInt(13)) : (8 + rng.nextInt(9)));
        int exoticRolls = isGalleon ? 3 : (isBrig ? 2 : 1);
        sloop.spawnAtLocation(level, new ItemStack(CurrentsofTrade.DOUBLOON.get(), doubloonAmt));
        for (int r = 0; r < exoticRolls; r++) {
            ItemStack exotic = switch (rng.nextInt(17)) {
                case 0 -> new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1);
                case 1 -> new ItemStack(CurrentsofTrade.DAMASCUS_STEEL.get(), 1);
                case 2 -> new ItemStack(CurrentsofTrade.ERMINE_PELT.get(), 1);
                case 3 -> new ItemStack(CurrentsofTrade.VELVET_BOLT.get(), 1);
                case 4 -> new ItemStack(CurrentsofTrade.JADE_FIGURINE.get(), 1);
                case 5 -> new ItemStack(CurrentsofTrade.MYRRH_RESIN.get(), 2);
                case 6 -> new ItemStack(CurrentsofTrade.SCRIMSHAW_CARVING.get(), 1);
                case 7 -> new ItemStack(CurrentsofTrade.CLOVE_JAR.get(), 2);
                case 8 -> new ItemStack(CurrentsofTrade.VENETIAN_GLASS.get(), 1);
                case 9 -> new ItemStack(CurrentsofTrade.LAPIS_SCARAB.get(), 1);
                case 10 -> new ItemStack(CurrentsofTrade.AMBERGRIS_CHUNK.get(), 1);
                case 11 -> new ItemStack(CurrentsofTrade.EBONY_CARVING.get(), 1);
                case 12 -> new ItemStack(CurrentsofTrade.SILVER_GOBLET.get(), 1);
                case 13 -> new ItemStack(CurrentsofTrade.RED_CORAL_BRANCH.get(), 1);
                case 14 -> new ItemStack(CurrentsofTrade.TURQUOISE_AMULET.get(), 1);
                case 15 -> new ItemStack(CurrentsofTrade.MALACHITE_BOX.get(), 1);
                default -> new ItemStack(CurrentsofTrade.LUMINOUS_PEARL.get(), 1);
            };
            sloop.spawnAtLocation(level, exotic);
        }
        if (isGalleon) {
            sloop.spawnAtLocation(level, new ItemStack(CurrentsofTrade.CANNONBALL_ITEM.get(), 10 + rng.nextInt(7)));
            sloop.spawnAtLocation(level, new ItemStack(CurrentsofTrade.GUILD_STRONGBOX.get(), 1));
            sloop.spawnAtLocation(level, new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 2));
        } else if (isBrig) {
            sloop.spawnAtLocation(level, new ItemStack(CurrentsofTrade.CANNONBALL_ITEM.get(), 6 + rng.nextInt(7)));
        }
        ItemStack bonus = rng.nextBoolean()
                ? new ItemStack(CurrentsofTrade.MESSAGE_IN_A_BOTTLE.get(), 1)
                : new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), isBrig ? 2 : (1 + rng.nextInt(2)));
        sloop.spawnAtLocation(level, bonus);

        level.playSound(null, sloop.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.85F, isGalleon ? 0.85F : (isBrig ? 1.0F : 1.2F));
        level.playSound(null, sloop.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.2F, 0.75F);
        level.sendParticles(ParticleTypes.EXPLOSION, sloop.getX(), sloop.getY() + 0.9, sloop.getZ(), isGalleon ? 16 : (isBrig ? 10 : 5), 1.8, 0.8, 1.8, 0.06);
        level.sendParticles(ParticleTypes.SPLASH, sloop.getX(), sloop.getY() + 0.4, sloop.getZ(), isGalleon ? 48 : 28, 2.2, 1.2, 2.2, 0.2);

        ServerPlayer sp = victor;
        if (sp == null) {
            var nearest = level.getNearestPlayer(sloop, 64.0D);
            if (nearest instanceof ServerPlayer nsp) sp = nsp;
        }
        if (sp != null) {
            GuildReputationData.awardReputation(level, sp, isGalleon ? 100 : (isBrig ? 50 : 25));
            String winKey = isGalleon ? "message.currents_of_trade.corsair_galleon_defeated"
                    : (isBrig ? "message.currents_of_trade.corsair_brig_defeated" : "message.currents_of_trade.corsair_defeated");
            sp.sendOverlayMessage(Component.translatable(winKey));
            if (sp.level().getServer() != null) {
                net.minecraft.advancements.AdvancementHolder adv = sp.level().getServer().getAdvancements()
                        .get(net.minecraft.resources.Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "scourge_of_the_corsairs"));
                if (adv != null) {
                    for (String c : adv.value().criteria().keySet()) {
                        sp.getAdvancements().award(adv, c);
                    }
                }
            }
        }
    }
}
