package com.lexovian.currentsoftrade.world.spawner;

import com.lexovian.currentsoftrade.Config;
import com.lexovian.currentsoftrade.CurrentsofTrade;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Spawns hostile Corsair Raider Sloops in deep/open ocean biomes near sailing players.
 * Respects Peaceful difficulty and Config.ENABLE_CORSAIR_RAIDS.
 */
public class CorsairRaiderSpawner {

    private static int tickCounter = 0;

    public static void serverTick(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD) return;
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        if (Config.ENABLE_CORSAIR_RAIDS != null && !Config.ENABLE_CORSAIR_RAIDS.get()) return;
        if (level.players().isEmpty()) return;

        int interval = (Config.CORSAIR_SPAWN_INTERVAL != null) ? Config.CORSAIR_SPAWN_INTERVAL.get() : 14400;
        if (++tickCounter < interval) return;
        tickCounter = 0;

        RandomSource rng = level.getRandom();
        if (rng.nextDouble() > 0.45D) return;

        List<ServerPlayer> oceanPlayers = level.players().stream()
                .filter(p -> !p.isSpectator() && !p.isCreative() && level.getBiome(p.blockPosition()).is(BiomeTags.IS_OCEAN))
                .toList();
        if (oceanPlayers.isEmpty()) return;

        ServerPlayer target = oceanPlayers.get(rng.nextInt(oceanPlayers.size()));
        AABB area = target.getBoundingBox().inflate(180.0D);
        if (!level.getEntitiesOfClass(SloopEntity.class, area, SloopEntity::isCorsairShip).isEmpty()) {
            return;
        }

        for (int attempt = 0; attempt < 10; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0D;
            double dist = 48.0D + rng.nextDouble() * 32.0D;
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

            SloopEntity sloop = new SloopEntity(level, x + 0.5D, waterPos.getY() + 0.45D, z + 0.5D);
            float yaw = (float) (Math.atan2(target.getZ() - z, target.getX() - x) * (180.0D / Math.PI)) - 90.0F;
            sloop.snapTo(x + 0.5D, waterPos.getY() + 0.45D, z + 0.5D, yaw, 0.0F);
            sloop.setCorsairShip(true);
            sloop.setSailColor(DyeColor.BLACK.getId());
            sloop.setBannerStack(new ItemStack(Items.RED_BANNER));
            sloop.setCustomName(Component.translatable("entity.currents_of_trade.corsair_sloop"));
            sloop.setCustomNameVisible(true);

            if (level.addFreshEntity(sloop)) {
                spawnCrewMember(level, sloop, x, waterPos, z, yaw, true);
                spawnCrewMember(level, sloop, x, waterPos, z, yaw, false);
                level.playSound(null, target.blockPosition(), CurrentsofTrade.SHIP_HORN_SOUND.get(), SoundSource.HOSTILE, 0.9F, 0.72F);
                target.sendOverlayMessage(Component.translatable("message.currents_of_trade.corsair_sighted"));
                return;
            }
        }
    }

    private static void spawnCrewMember(ServerLevel level, SloopEntity sloop, int x, BlockPos waterPos, int z, float yaw, boolean captain) {
        Mob raider;
        if (captain) {
            var pillager = EntityType.PILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (pillager == null) return;
            pillager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
            pillager.setCustomName(Component.translatable("entity.currents_of_trade.corsair_captain"));
            raider = pillager;
        } else {
            var skeleton = EntityType.SKELETON.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
            if (skeleton == null) return;
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            skeleton.setCustomName(Component.translatable("entity.currents_of_trade.corsair_deckhand"));
            raider = skeleton;
        }
        raider.snapTo(x + 0.5D, waterPos.getY() + 0.9D, z + 0.5D, yaw, 0.0F);
        raider.setPersistenceRequired();
        if (level.addFreshEntity(raider)) {
            raider.startRiding(sloop, true, false);
        }
    }

    /**
     * Drops Corsair Spoils and awards Guild Reputation + advancement when a Corsair Sloop is sunk.
     */
    public static void dropCorsairSpoils(ServerLevel level, SloopEntity sloop, @Nullable ServerPlayer victor) {
        RandomSource rng = level.getRandom();
        ItemStack doubloons = new ItemStack(CurrentsofTrade.DOUBLOON.get(), 8 + rng.nextInt(9));
        ItemStack exotic = switch (rng.nextInt(10)) {
            case 0 -> new ItemStack(CurrentsofTrade.SILK_BALE.get(), 1);
            case 1 -> new ItemStack(CurrentsofTrade.DAMASCUS_STEEL.get(), 1);
            case 2 -> new ItemStack(CurrentsofTrade.ERMINE_PELT.get(), 1);
            case 3 -> new ItemStack(CurrentsofTrade.VELVET_BOLT.get(), 1);
            case 4 -> new ItemStack(CurrentsofTrade.JADE_FIGURINE.get(), 1);
            case 5 -> new ItemStack(CurrentsofTrade.MYRRH_RESIN.get(), 2);
            case 6 -> new ItemStack(CurrentsofTrade.SCRIMSHAW_CARVING.get(), 1);
            case 7 -> new ItemStack(CurrentsofTrade.CLOVE_JAR.get(), 2);
            case 8 -> new ItemStack(CurrentsofTrade.VENETIAN_GLASS.get(), 1);
            default -> new ItemStack(CurrentsofTrade.LUMINOUS_PEARL.get(), 1);
        };
        ItemStack bonus = rng.nextBoolean()
                ? new ItemStack(CurrentsofTrade.MESSAGE_IN_A_BOTTLE.get(), 1)
                : new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get(), 1 + rng.nextInt(2));

        sloop.spawnAtLocation(level, doubloons);
        sloop.spawnAtLocation(level, exotic);
        sloop.spawnAtLocation(level, bonus);

        level.playSound(null, sloop.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 0.7F, 1.2F);
        level.sendParticles(ParticleTypes.EXPLOSION, sloop.getX(), sloop.getY() + 0.8, sloop.getZ(), 5, 1.0, 0.5, 1.0, 0.05);

        ServerPlayer sp = victor;
        if (sp == null) {
            var nearest = level.getNearestPlayer(sloop, 48.0D);
            if (nearest instanceof ServerPlayer nsp) sp = nsp;
        }
        if (sp != null) {
            GuildReputationData.awardReputation(level, sp, 25);
            sp.sendOverlayMessage(Component.translatable("message.currents_of_trade.corsair_defeated"));
            if (level.getServer() != null) {
                net.minecraft.advancements.AdvancementHolder adv = level.getServer().getAdvancements()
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
