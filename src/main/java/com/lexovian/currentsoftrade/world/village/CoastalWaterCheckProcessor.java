package com.lexovian.currentsoftrade.world.village;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Processor ensuring village docks only generate when facing natural water bodies (oceans, rivers).
 * - Safe chunk access: checks hasChunk() before reading any block/fluid, preventing WorldGenRegion crashes.
 * - Multi-chunk consistent: caches both accepted and rejected dock positions so docks spanning chunk
 *   boundaries are always placed or rejected as a complete unit (with full pilings and loot in all chunks).
 * - Enforces minimum distance between docks so normal villages get 1 dock and huge coastal villages get at most 2.
 */
public class CoastalWaterCheckProcessor extends StructureProcessor {
    private static final Logger LOGGER = LoggerFactory.getLogger(CoastalWaterCheckProcessor.class);
    public static final MapCodec<CoastalWaterCheckProcessor> CODEC = RecordCodecBuilder.mapCodec(
            instance -> instance.group(
                    Codec.STRING.optionalFieldOf("palette", "auto").forGetter(p -> p.forcedPalette)
            ).apply(instance, CoastalWaterCheckProcessor::new)
    );

    private final String forcedPalette;

    public CoastalWaterCheckProcessor() {
        this("auto");
    }

    public CoastalWaterCheckProcessor(String forcedPalette) {
        this.forcedPalette = (forcedPalette == null || forcedPalette.isBlank()) ? "auto" : forcedPalette.toLowerCase(java.util.Locale.ROOT);
    }

    private static final int MIN_WATER_BLOCKS = 6;
    private static final int MIN_DISTANCE_BETWEEN_DOCKS = 85;
    private static final int VILLAGE_CLUSTER_RADIUS = 180;
    private static final int MAX_DOCKS_PER_CLUSTER = 2;

    // Bounded cache tracking recently accepted dock positions in memory
    private static final Map<BlockPos, Long> PLACED_DOCKS = Collections.synchronizedMap(
            new LinkedHashMap<>(128, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<BlockPos, Long> eldest) {
                    return size() > 500;
                }
            }
    );

    // Bounded cache tracking recently rejected dock positions so multi-chunk docks never place partial slices
    private static final Map<BlockPos, Long> REJECTED_DOCKS = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<BlockPos, Long> eldest) {
                    return size() > 1000;
                }
            }
    );

    public static List<BlockPos> getPlacedDocks() {
        synchronized (PLACED_DOCKS) {
            return new ArrayList<>(PLACED_DOCKS.keySet());
        }
    }

    public static void clearCache() {
        synchronized (PLACED_DOCKS) {
            PLACED_DOCKS.clear();
        }
        synchronized (REJECTED_DOCKS) {
            REJECTED_DOCKS.clear();
        }
    }


    @Override
    protected StructureProcessorType<?> getType() {
        return CurrentsofTrade.COASTAL_WATER_CHECK.get();
    }

    private static boolean isFrozenWaterBiome(ServerLevelAccessor level, BlockPos pos) {
        try {
            if (!level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) return false;
            var holder = level.getBiome(pos);
            String path = holder.unwrapKey().map(k -> k.location().getPath()).orElse("");
            if (path.contains("frozen") || path.contains("ice")) return true;
            if (holder.is(net.minecraft.world.level.biome.Biomes.FROZEN_RIVER)
                    || holder.is(net.minecraft.world.level.biome.Biomes.FROZEN_OCEAN)
                    || holder.is(net.minecraft.world.level.biome.Biomes.DEEP_FROZEN_OCEAN)) {
                return true;
            }
            // Also reject any water column cold enough for FreezeTopLayerFeature to freeze it to ice after structure gen!
            return holder.value().coldEnoughToSnow(pos);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void markRejected(BlockPos pierWorldPos) {
        synchronized (REJECTED_DOCKS) {
            REJECTED_DOCKS.put(pierWorldPos, System.currentTimeMillis());
        }
    }

    @Override
    public List<StructureTemplate.StructureBlockInfo> finalizeProcessing(
            ServerLevelAccessor serverLevel,
            BlockPos offset,
            BlockPos pos,
            List<StructureTemplate.StructureBlockInfo> originalBlockInfos,
            List<StructureTemplate.StructureBlockInfo> processedBlockInfos,
            StructurePlaceSettings settings
    ) {
        if (processedBlockInfos == null || processedBlockInfos.isEmpty()) {
            return processedBlockInfos;
        }

        try {
            // Deterministic entrance, centerline seaward reference, and pier tip across all chunks of the same dock (15x8x17 layout)
            BlockPos entranceWorldPos = StructureTemplate.calculateRelativePosition(settings, new BlockPos(7, 1, 0)).offset(offset);
            BlockPos seawardCenterPos = StructureTemplate.calculateRelativePosition(settings, new BlockPos(7, 1, 15)).offset(offset);
            BlockPos pierWorldPos = StructureTemplate.calculateRelativePosition(settings, new BlockPos(10, 1, 15)).offset(offset);

            // If an earlier chunk of this exact dock already rejected it, reject this chunk too
            synchronized (REJECTED_DOCKS) {
                for (BlockPos rejected : REJECTED_DOCKS.keySet()) {
                    if (rejected.distSqr(pierWorldPos) < 9) {
                        return List.of();
                    }
                }
            }

            // Check if an earlier chunk of this exact dock already accepted it, or if another nearby dock conflicts
            boolean alreadyAcceptedSameDock = false;
            synchronized (PLACED_DOCKS) {
                int nearbyClusterDocks = 0;
                for (BlockPos placed : PLACED_DOCKS.keySet()) {
                    double dSq = placed.distSqr(pierWorldPos);
                    if (dSq < 25) {
                        alreadyAcceptedSameDock = true;
                        break;
                    }
                    if (dSq < (MIN_DISTANCE_BETWEEN_DOCKS * MIN_DISTANCE_BETWEEN_DOCKS)) {
                        LOGGER.info("[Currents of Trade] Rejecting duplicate dock at {}: another dock already placed at {} within {} blocks.",
                                pierWorldPos, placed, MIN_DISTANCE_BETWEEN_DOCKS);
                        markRejected(pierWorldPos);
                        return List.of();
                    }
                    if (dSq < (VILLAGE_CLUSTER_RADIUS * VILLAGE_CLUSTER_RADIUS)) {
                        nearbyClusterDocks++;
                        if (nearbyClusterDocks >= MAX_DOCKS_PER_CLUSTER) {
                            LOGGER.info("[Currents of Trade] Rejecting extra dock at {}: large village cluster already has {} docks.",
                                    pierWorldPos, nearbyClusterDocks);
                            markRejected(pierWorldPos);
                            return List.of();
                        }
                    }
                }
            }

            if (!alreadyAcceptedSameDock) {
                // Exact cardinal forward vector facing away from village into the water (from X=7,Z=0 -> X=7,Z=15)
                int rawDx = seawardCenterPos.getX() - entranceWorldPos.getX();
                int rawDz = seawardCenterPos.getZ() - entranceWorldPos.getZ();
                int fX = Integer.signum(rawDx);
                int fZ = Integer.signum(rawDz);
                if (fX == 0 && fZ == 0) fZ = 1;
                int rX = -fZ;
                int rZ = fX;

                // Reject if the pier deck itself is submerged underwater or encased in ice
                if (serverLevel.hasChunk(pierWorldPos.getX() >> 4, pierWorldPos.getZ() >> 4)) {
                    if (serverLevel.getFluidState(pierWorldPos.above()).is(FluidTags.WATER)
                            || serverLevel.getBlockState(pierWorldPos.above()).is(Blocks.WATER)
                            || serverLevel.getBlockState(pierWorldPos).is(net.minecraft.tags.BlockTags.ICE)) {
                        markRejected(pierWorldPos);
                        return List.of();
                    }
                }

                // Strict frozen-water gate: NEVER spawn on frozen_river, frozen_ocean, deep_frozen_ocean, or freezing water
                // (surface ice forms AFTER structure gen, so we check the biome directly!)
                BlockPos[] frozenProbes = new BlockPos[] {
                        StructureTemplate.calculateRelativePosition(settings, new BlockPos(4, 1, 12)).offset(offset),
                        StructureTemplate.calculateRelativePosition(settings, new BlockPos(5, 1, 15)).offset(offset),
                        pierWorldPos,
                        StructureTemplate.calculateRelativePosition(settings, new BlockPos(7, 1, 19)).offset(offset)
                };
                for (BlockPos wp : frozenProbes) {
                    if (!serverLevel.hasChunk(wp.getX() >> 4, wp.getZ() >> 4)) continue;
                    if (isFrozenWaterBiome(serverLevel, wp)) {
                        LOGGER.info("[Currents of Trade] Rejecting dock placement on frozen water biome at {}", wp);
                        markRejected(pierWorldPos);
                        return List.of();
                    }
                }

                // Reject if any ice is present around or in front of the dock (allows Snowy coastal villages bordering unfrozen ocean)
                for (int f = -2; f <= 6; f++) {
                    for (int s = -3; s <= 3; s++) {
                        for (int dy = -4; dy <= 1; dy++) {
                            BlockPos check = pierWorldPos.offset(fX * f + rX * s, dy, fZ * f + rZ * s);
                            if (!serverLevel.hasChunk(check.getX() >> 4, check.getZ() >> 4)) {
                                continue;
                            }
                            if (serverLevel.getBlockState(check).is(net.minecraft.tags.BlockTags.ICE)) {
                                LOGGER.info("[Currents of Trade] Rejecting dock placement on frozen water/ice at {}", pierWorldPos);
                                markRejected(pierWorldPos);
                                return List.of();
                            }
                        }
                    }
                }

                // Verify genuine open, unfrozen surface-water COLUMNS (never double-counting vertical depth!)
                // directly in template-local coordinates for all 3 zones:
                //  1) Ship Berth alongside Mooring Bollards (X=2..6, Z=10..16) -> must be water so ships can actually dock!
                //  2) Pier Outer Span (X=9..11, Z=12..16) -> pier must extend out over water
                //  3) Seaward Approach (X=3..11, Z=18..20) -> open channel to sail in/out
                int berthWaterCols = 0;
                int berthChecked = 0;
                for (int lx : new int[]{2, 4, 6}) {
                    for (int lz : new int[]{10, 12, 14, 16}) {
                        BlockPos colTop = StructureTemplate.calculateRelativePosition(settings, new BlockPos(lx, 1, lz)).offset(offset);
                        if (!serverLevel.hasChunk(colTop.getX() >> 4, colTop.getZ() >> 4)) continue;
                        berthChecked++;
                        if (isOpenSurfaceWaterColumn(serverLevel, colTop, 6)) {
                            berthWaterCols++;
                        }
                    }
                }

                int pierWaterCols = 0;
                int pierChecked = 0;
                for (int lx : new int[]{9, 11}) {
                    for (int lz : new int[]{12, 14, 16}) {
                        BlockPos colTop = StructureTemplate.calculateRelativePosition(settings, new BlockPos(lx, 1, lz)).offset(offset);
                        if (!serverLevel.hasChunk(colTop.getX() >> 4, colTop.getZ() >> 4)) continue;
                        pierChecked++;
                        if (isOpenSurfaceWaterColumn(serverLevel, colTop, 6)) {
                            pierWaterCols++;
                        }
                    }
                }

                int approachWaterCols = 0;
                int approachChecked = 0;
                for (int lx : new int[]{3, 6, 9, 11}) {
                    for (int lz : new int[]{18, 20}) {
                        BlockPos colTop = StructureTemplate.calculateRelativePosition(settings, new BlockPos(lx, 1, lz)).offset(offset);
                        if (!serverLevel.hasChunk(colTop.getX() >> 4, colTop.getZ() >> 4)) continue;
                        approachChecked++;
                        if (isOpenSurfaceWaterColumn(serverLevel, colTop, 6)) {
                            approachWaterCols++;
                        }
                    }
                }

                boolean berthOk = berthChecked > 0 && berthWaterCols >= Math.max(4, (berthChecked * 3) / 4);
                boolean pierOk = pierChecked > 0 && pierWaterCols >= Math.max(2, (pierChecked * 2) / 3);
                boolean approachOk = approachChecked == 0 || approachWaterCols >= Math.max(2, approachChecked / 2);

                if (!berthOk || !pierOk || !approachOk) {
                    LOGGER.info("[Currents of Trade] Rejecting dock placement at {}: dry berth/pier (berth={}/{}, pier={}/{}, approach={}/{})",
                            pierWorldPos, berthWaterCols, berthChecked, pierWaterCols, pierChecked, approachWaterCols, approachChecked);
                    markRejected(pierWorldPos);
                    return List.of();
                }

                // Reject if the seaward pier itself is buried inside a hill or cliffside (land-side entrance slopes are carved cleanly)
                int buriedBlocks = 0;
                for (int step = 8; step <= 14; step += 2) {
                    BlockPos mid = StructureTemplate.calculateRelativePosition(settings, new BlockPos(10, 3, step)).offset(offset);
                    if (serverLevel.hasChunk(mid.getX() >> 4, mid.getZ() >> 4)) {
                        var st = serverLevel.getBlockState(mid);
                        if (!st.isAir() && !st.canBeReplaced() && !serverLevel.getFluidState(mid).is(FluidTags.WATER)) {
                            buriedBlocks++;
                        }
                    }
                }
                if (buriedBlocks >= 3) {
                    LOGGER.info("[Currents of Trade] Rejecting buried dock placement at {} (buriedBlocks={})", pierWorldPos, buriedBlocks);
                    markRejected(pierWorldPos);
                    return List.of();
                }

                synchronized (PLACED_DOCKS) {
                    PLACED_DOCKS.put(pierWorldPos, System.currentTimeMillis());
                }
                LOGGER.info("[Currents of Trade] Successfully placed village dock facing water at {} (berth={}/{}, pier={}/{}, approach={}/{})",
                        pierWorldPos, berthWaterCols, berthChecked, pierWaterCols, pierChecked, approachWaterCols, approachChecked);
            }

            // Resolve village palette directly from the village pool type (never misled by shoreline river/beach biomes!)
            VillagePalette palette = resolveForcedOrBiomePalette(this.forcedPalette, serverLevel, entranceWorldPos, seawardCenterPos);

            // Populate chests/barrels with maritime loot tables, swap biome palette blocks, and extend pilings/foundations down to the seabed
            List<StructureTemplate.StructureBlockInfo> result = new ArrayList<>(processedBlockInfos.size() + 64);
            for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
                net.minecraft.world.level.block.state.BlockState mappedState = palette.remap(info.state());
                if (mappedState.is(CurrentsofTrade.NAVIGATION_BUOY.get())) {
                    // Snap offshore Navigation Buoy directly onto the real water surface (air above water)
                    BlockPos snapped = findWaterSurfaceAbove(serverLevel, info.pos());
                    if (snapped != null) {
                        result.add(new StructureTemplate.StructureBlockInfo(snapped, mappedState, null));
                    }
                    continue;
                }
                if (mappedState.is(Blocks.CHEST) || mappedState.is(Blocks.BARREL)) {
                    net.minecraft.nbt.CompoundTag tag = info.nbt() != null ? info.nbt().copy() : new net.minecraft.nbt.CompoundTag();
                    if (!tag.contains("LootTable", net.minecraft.nbt.Tag.TAG_STRING)) {
                        String lootTable = mappedState.is(Blocks.CHEST)
                                ? "currents_of_trade:chests/village_dock"
                                : "minecraft:chests/village/village_fisher";
                        tag.putString("LootTable", lootTable);
                        tag.putLong("LootTableSeed", serverLevel.getRandom().nextLong());
                        result.add(new StructureTemplate.StructureBlockInfo(info.pos(), mappedState, tag));
                        continue;
                    }
                }
                result.add(new StructureTemplate.StructureBlockInfo(info.pos(), mappedState, info.nbt()));
            }

            if (originalBlockInfos != null && originalBlockInfos.size() == processedBlockInfos.size()) {
                Set<BlockPos> occupied = new HashSet<>(processedBlockInfos.size() * 2);
                for (StructureTemplate.StructureBlockInfo info : processedBlockInfos) {
                    occupied.add(info.pos());
                }
                Set<BlockPos> carved = new HashSet<>();

                for (int i = 0; i < originalBlockInfos.size(); i++) {
                    StructureTemplate.StructureBlockInfo orig = originalBlockInfos.get(i);
                    BlockPos worldBlockPos = processedBlockInfos.get(i).pos();

                    // Carve intruding shoreline grass/dirt/foliage above dock floor & pier walkway planks
                    if (orig.pos().getY() <= 1 && (orig.state().is(Blocks.OAK_PLANKS)
                            || orig.state().is(Blocks.SPRUCE_PLANKS)
                            || orig.state().is(Blocks.SPRUCE_SLAB)
                            || orig.state().is(Blocks.COBBLESTONE)
                            || orig.state().is(Blocks.STONE_BRICKS))) {
                        for (int dy = 1; dy <= 3; dy++) {
                            BlockPos abovePos = worldBlockPos.above(dy);
                            if (occupied.contains(abovePos) || carved.contains(abovePos)) continue;
                            if (!serverLevel.hasChunk(abovePos.getX() >> 4, abovePos.getZ() >> 4)) continue;
                            var existing = serverLevel.getBlockState(abovePos);
                            if (!existing.isAir() && !serverLevel.getFluidState(abovePos).is(FluidTags.WATER)) {
                                carved.add(abovePos);
                                result.add(new StructureTemplate.StructureBlockInfo(abovePos, Blocks.AIR.defaultBlockState(), null));
                            }
                        }
                    }

                    if (orig.pos().getY() == 0) {
                        BlockPos worldBottomPos = worldBlockPos;
                        boolean isPiling = orig.state().is(Blocks.STRIPPED_SPRUCE_LOG);
                        boolean isFoundation = orig.state().is(Blocks.COBBLESTONE) || orig.state().is(Blocks.STONE_BRICKS);

                        if (isPiling || isFoundation) {
                            net.minecraft.world.level.block.state.BlockState extensionState = isPiling
                                    ? palette.pilingState()
                                    : palette.foundationState();

                            BlockPos.MutableBlockPos down = worldBottomPos.mutable().move(net.minecraft.core.Direction.DOWN);
                            for (int depth = 0; depth < 30 && down.getY() > serverLevel.getMinBuildHeight(); depth++) {
                                if (!serverLevel.hasChunk(down.getX() >> 4, down.getZ() >> 4)) {
                                    break;
                                }
                                net.minecraft.world.level.block.state.BlockState current = serverLevel.getBlockState(down);
                                if (current.is(Blocks.WATER) || serverLevel.getFluidState(down).is(FluidTags.WATER) || current.isAir() || current.is(Blocks.SEAGRASS) || current.is(Blocks.TALL_SEAGRASS) || current.is(Blocks.KELP) || current.is(Blocks.KELP_PLANT)) {
                                    StructureTemplate.StructureBlockInfo added = new StructureTemplate.StructureBlockInfo(down.immutable(), extensionState, null);
                                    result.add(added);
                                    down.move(net.minecraft.core.Direction.DOWN);
                                } else {
                                    break;
                                }
                            }
                        }
                    }
                }
            }

            return result;

        } catch (Throwable t) {
            LOGGER.warn("[Currents of Trade] Exception in CoastalWaterCheckProcessor at {}, rejecting dock safely: {}", pos, t.getMessage());
            return List.of();
        }
    }

    private enum VillagePalette {
        PLAINS, DESERT, SAVANNA, TAIGA, SNOWY, JUNGLE;

        net.minecraft.world.level.block.state.BlockState foundationState() {
            return switch (this) {
                case DESERT -> Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                case SAVANNA -> Blocks.TERRACOTTA.defaultBlockState();
                case TAIGA -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                case SNOWY -> Blocks.STONE_BRICKS.defaultBlockState();
                case JUNGLE -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                default -> Blocks.COBBLESTONE.defaultBlockState();
            };
        }

        net.minecraft.world.level.block.state.BlockState pilingState() {
            var block = switch (this) {
                case DESERT -> Blocks.CUT_SANDSTONE;
                case SAVANNA -> Blocks.STRIPPED_ACACIA_LOG;
                case JUNGLE -> Blocks.STRIPPED_JUNGLE_LOG;
                default -> Blocks.STRIPPED_SPRUCE_LOG;
            };
            var st = block.defaultBlockState();
            if (st.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)) {
                st = st.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, net.minecraft.core.Direction.Axis.Y);
            }
            return st;
        }

        net.minecraft.world.level.block.state.BlockState remap(net.minecraft.world.level.block.state.BlockState in) {
            if (this == PLAINS) return in;
            var b = in.getBlock();
            return switch (this) {
                case DESERT -> {
                    if (b == Blocks.OAK_PLANKS) yield Blocks.SMOOTH_SANDSTONE.defaultBlockState();
                    if (b == Blocks.SPRUCE_PLANKS) yield Blocks.CUT_SANDSTONE.defaultBlockState();
                    if (b == Blocks.COBBLESTONE) yield Blocks.SANDSTONE.defaultBlockState();
                    if (b == Blocks.STONE_BRICKS) yield Blocks.CHISELED_SANDSTONE.defaultBlockState();
                    if (b == Blocks.OAK_LOG) yield Blocks.CUT_SANDSTONE.defaultBlockState();
                    if (b == Blocks.STRIPPED_SPRUCE_LOG) yield Blocks.CUT_SANDSTONE.defaultBlockState();
                    if (b == Blocks.OAK_FENCE) yield copyFence(in, Blocks.SANDSTONE_WALL);
                    if (b == Blocks.BLUE_WOOL) yield Blocks.ORANGE_WOOL.defaultBlockState();
                    if (b == Blocks.WHITE_WOOL) yield Blocks.YELLOW_WOOL.defaultBlockState();
                    if (b == CurrentsofTrade.WOOL_BALE_BLOCK.get()) yield CurrentsofTrade.SALT_CRATE_BLOCK.get().defaultBlockState();
                    if (b == CurrentsofTrade.SUGAR_CRATE_BLOCK.get()) yield CurrentsofTrade.SPICE_CRATE_BLOCK.get().defaultBlockState();
                    yield in;
                }
                case SAVANNA -> {
                    if (b == Blocks.OAK_PLANKS) yield Blocks.ACACIA_PLANKS.defaultBlockState();
                    if (b == Blocks.SPRUCE_PLANKS) yield Blocks.STRIPPED_ACACIA_WOOD.defaultBlockState();
                    if (b == Blocks.COBBLESTONE) yield Blocks.TERRACOTTA.defaultBlockState();
                    if (b == Blocks.STONE_BRICKS) yield Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                    if (b == Blocks.OAK_LOG) yield copyAxis(in, Blocks.ACACIA_LOG);
                    if (b == Blocks.STRIPPED_SPRUCE_LOG) yield copyAxis(in, Blocks.STRIPPED_ACACIA_LOG);
                    if (b == Blocks.OAK_FENCE) yield copyFence(in, Blocks.ACACIA_FENCE);
                    if (b == Blocks.BLUE_WOOL) yield Blocks.RED_WOOL.defaultBlockState();
                    if (b == Blocks.WHITE_WOOL) yield Blocks.YELLOW_WOOL.defaultBlockState();
                    if (b == CurrentsofTrade.WOOL_BALE_BLOCK.get()) yield CurrentsofTrade.SALT_CRATE_BLOCK.get().defaultBlockState();
                    yield in;
                }
                case TAIGA -> {
                    if (b == Blocks.OAK_PLANKS) yield Blocks.SPRUCE_PLANKS.defaultBlockState();
                    if (b == Blocks.SPRUCE_PLANKS) yield Blocks.DARK_OAK_PLANKS.defaultBlockState();
                    if (b == Blocks.COBBLESTONE) yield Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                    if (b == Blocks.OAK_LOG) yield copyAxis(in, Blocks.SPRUCE_LOG);
                    if (b == Blocks.OAK_FENCE) yield copyFence(in, Blocks.SPRUCE_FENCE);
                    if (b == Blocks.BLUE_WOOL) yield Blocks.CYAN_WOOL.defaultBlockState();
                    if (b == CurrentsofTrade.WOOL_BALE_BLOCK.get()) yield CurrentsofTrade.FISH_CRATE_BLOCK.get().defaultBlockState();
                    if (b == CurrentsofTrade.SUGAR_CRATE_BLOCK.get()) yield CurrentsofTrade.SALT_CRATE_BLOCK.get().defaultBlockState();
                    if (b == CurrentsofTrade.SPICE_CRATE_BLOCK.get()) yield CurrentsofTrade.FISH_CRATE_BLOCK.get().defaultBlockState();
                    yield in;
                }
                case SNOWY -> {
                    if (b == Blocks.OAK_PLANKS) yield Blocks.SPRUCE_PLANKS.defaultBlockState();
                    if (b == Blocks.SPRUCE_PLANKS) yield Blocks.BIRCH_PLANKS.defaultBlockState();
                    if (b == Blocks.COBBLESTONE) yield Blocks.STONE_BRICKS.defaultBlockState();
                    if (b == Blocks.OAK_LOG) yield copyAxis(in, Blocks.SPRUCE_LOG);
                    if (b == Blocks.OAK_FENCE) yield copyFence(in, Blocks.SPRUCE_FENCE);
                    if (b == Blocks.BLUE_WOOL) yield Blocks.LIGHT_BLUE_WOOL.defaultBlockState();
                    if (b == CurrentsofTrade.WOOL_BALE_BLOCK.get()) yield CurrentsofTrade.FISH_CRATE_BLOCK.get().defaultBlockState();
                    if (b == CurrentsofTrade.SUGAR_CRATE_BLOCK.get()) yield CurrentsofTrade.SALT_CRATE_BLOCK.get().defaultBlockState();
                    if (b == CurrentsofTrade.SPICE_CRATE_BLOCK.get()) yield CurrentsofTrade.FISH_CRATE_BLOCK.get().defaultBlockState();
                    yield in;
                }
                case JUNGLE -> {
                    if (b == Blocks.OAK_PLANKS) yield Blocks.JUNGLE_PLANKS.defaultBlockState();
                    if (b == Blocks.SPRUCE_PLANKS) yield Blocks.BAMBOO_PLANKS.defaultBlockState();
                    if (b == Blocks.COBBLESTONE) yield Blocks.MOSSY_COBBLESTONE.defaultBlockState();
                    if (b == Blocks.OAK_LOG) yield copyAxis(in, Blocks.JUNGLE_LOG);
                    if (b == Blocks.STRIPPED_SPRUCE_LOG) yield copyAxis(in, Blocks.STRIPPED_JUNGLE_LOG);
                    if (b == Blocks.OAK_FENCE) yield copyFence(in, Blocks.JUNGLE_FENCE);
                    if (b == Blocks.BLUE_WOOL) yield Blocks.LIME_WOOL.defaultBlockState();
                    if (b == Blocks.WHITE_WOOL) yield Blocks.YELLOW_WOOL.defaultBlockState();
                    if (b == CurrentsofTrade.WOOL_BALE_BLOCK.get()) yield CurrentsofTrade.COCOA_CRATE_BLOCK.get().defaultBlockState();
                    if (b == CurrentsofTrade.SUGAR_CRATE_BLOCK.get()) yield CurrentsofTrade.COCOA_CRATE_BLOCK.get().defaultBlockState();
                    yield in;
                }
                default -> in;
            };
        }

        private static net.minecraft.world.level.block.state.BlockState copyAxis(
                net.minecraft.world.level.block.state.BlockState src, net.minecraft.world.level.block.Block dst) {
            var st = dst.defaultBlockState();
            if (src.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)
                    && st.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS)) {
                st = st.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                        src.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS));
            }
            return st;
        }

        private static net.minecraft.world.level.block.state.BlockState copyFence(
                net.minecraft.world.level.block.state.BlockState src, net.minecraft.world.level.block.Block dst) {
            var st = dst.defaultBlockState();
            if (dst instanceof net.minecraft.world.level.block.WallBlock) {
                var n = src.hasProperty(net.minecraft.world.level.block.CrossCollisionBlock.NORTH) && src.getValue(net.minecraft.world.level.block.CrossCollisionBlock.NORTH);
                var s = src.hasProperty(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH) && src.getValue(net.minecraft.world.level.block.CrossCollisionBlock.SOUTH);
                var e = src.hasProperty(net.minecraft.world.level.block.CrossCollisionBlock.EAST) && src.getValue(net.minecraft.world.level.block.CrossCollisionBlock.EAST);
                var w = src.hasProperty(net.minecraft.world.level.block.CrossCollisionBlock.WEST) && src.getValue(net.minecraft.world.level.block.CrossCollisionBlock.WEST);
                st = st.setValue(net.minecraft.world.level.block.WallBlock.UP, true)
                       .setValue(net.minecraft.world.level.block.WallBlock.NORTH_WALL, n ? net.minecraft.world.level.block.state.properties.WallSide.LOW : net.minecraft.world.level.block.state.properties.WallSide.NONE)
                       .setValue(net.minecraft.world.level.block.WallBlock.SOUTH_WALL, s ? net.minecraft.world.level.block.state.properties.WallSide.LOW : net.minecraft.world.level.block.state.properties.WallSide.NONE)
                       .setValue(net.minecraft.world.level.block.WallBlock.EAST_WALL, e ? net.minecraft.world.level.block.state.properties.WallSide.LOW : net.minecraft.world.level.block.state.properties.WallSide.NONE)
                       .setValue(net.minecraft.world.level.block.WallBlock.WEST_WALL, w ? net.minecraft.world.level.block.state.properties.WallSide.LOW : net.minecraft.world.level.block.state.properties.WallSide.NONE);
                return st;
            }
            for (var prop : new net.minecraft.world.level.block.state.properties.BooleanProperty[]{
                    net.minecraft.world.level.block.CrossCollisionBlock.NORTH,
                    net.minecraft.world.level.block.CrossCollisionBlock.SOUTH,
                    net.minecraft.world.level.block.CrossCollisionBlock.EAST,
                    net.minecraft.world.level.block.CrossCollisionBlock.WEST
            }) {
                if (src.hasProperty(prop) && st.hasProperty(prop)) {
                    st = st.setValue(prop, src.getValue(prop));
                }
            }
            return st;
        }
    }

    /**
     * Checks from above deck level downward (dy = +2 down to -maxDepth) that this (x, z) column reaches
     * open, unfrozen surface water without encountering any solid terrain (grass, dirt, sand, stone, ice) first.
     */
    private static boolean isOpenSurfaceWaterColumn(ServerLevelAccessor level, BlockPos colTop, int maxDepth) {
        if (!level.hasChunk(colTop.getX() >> 4, colTop.getZ() >> 4)) return false;
        for (int dy = 2; dy >= -maxDepth; dy--) {
            BlockPos p = colTop.offset(0, dy, 0);
            var st = level.getBlockState(p);
            if (st.is(net.minecraft.tags.BlockTags.ICE)) return false;
            if (level.getFluidState(p).is(FluidTags.WATER) || st.is(Blocks.WATER)) {
                return true;
            }
            if (!st.isAir() && !st.canBeReplaced() && !st.is(Blocks.LILY_PAD) && !st.is(Blocks.SNOW)) {
                // Solid terrain (grass, dirt, sand, stone, cliff) blocks this column -> NOT open water!
                return false;
            }
        }
        return false;
    }

    @org.jetbrains.annotations.Nullable
    private static BlockPos findWaterSurfaceAbove(ServerLevelAccessor level, BlockPos origin) {
        if (!level.hasChunk(origin.getX() >> 4, origin.getZ() >> 4)) return null;
        for (int dy = 3; dy >= -4; dy--) {
            BlockPos candidate = origin.offset(0, dy, 0);
            if (level.getFluidState(candidate.below()).is(FluidTags.WATER)
                    && level.getFluidState(candidate).isEmpty()
                    && (level.getBlockState(candidate).isAir() || level.getBlockState(candidate).canBeReplaced())) {
                return candidate;
            }
        }
        return null;
    }

    private static VillagePalette resolveForcedOrBiomePalette(String forcedPalette, ServerLevelAccessor level, BlockPos entrancePos, BlockPos pierPos) {
        if (forcedPalette != null && !"auto".equals(forcedPalette)) {
            return switch (forcedPalette) {
                case "desert" -> VillagePalette.DESERT;
                case "savanna" -> VillagePalette.SAVANNA;
                case "taiga" -> VillagePalette.TAIGA;
                case "snowy" -> VillagePalette.SNOWY;
                case "jungle" -> VillagePalette.JUNGLE;
                case "plains" -> VillagePalette.PLAINS;
                default -> resolveBiomePalette(level, entrancePos, pierPos);
            };
        }
        return resolveBiomePalette(level, entrancePos, pierPos);
    }

    private static VillagePalette resolveBiomePalette(ServerLevelAccessor level, BlockPos entrancePos, BlockPos pierPos) {
        int fX = Integer.signum(pierPos.getX() - entrancePos.getX());
        int fZ = Integer.signum(pierPos.getZ() - entrancePos.getZ());
        if (fX == 0 && fZ == 0) fZ = 1;
        int rX = -fZ;
        int rZ = fX;

        // Check entrance first, then inland behind the dock and to both sides in case the shoreline itself is a river/beach biome
        BlockPos[] probes = new BlockPos[] {
                entrancePos,
                entrancePos.offset(-fX * 6, 0, -fZ * 6),
                entrancePos.offset(-fX * 12, 0, -fZ * 12),
                entrancePos.offset(-fX * 6 + rX * 8, 0, -fZ * 6 + rZ * 8),
                entrancePos.offset(-fX * 6 - rX * 8, 0, -fZ * 6 - rZ * 8)
        };
        for (BlockPos probe : probes) {
            try {
                if (!level.hasChunk(probe.getX() >> 4, probe.getZ() >> 4)) continue;
                String name = level.getBiome(probe).unwrapKey().map(k -> k.location().getPath()).orElse("");
                if (name.contains("desert") || name.contains("badlands")) return VillagePalette.DESERT;
                if (name.contains("savanna")) return VillagePalette.SAVANNA;
                if (name.contains("jungle") || name.contains("mangrove")) return VillagePalette.JUNGLE;
                if (name.contains("snowy") || name.contains("frozen") || name.contains("ice")) return VillagePalette.SNOWY;
                if (name.contains("taiga") || name.contains("grove")) return VillagePalette.TAIGA;
                if (name.contains("plains") || name.contains("meadow")) return VillagePalette.PLAINS;
            } catch (Throwable ignored) {}
        }
        return VillagePalette.PLAINS;
    }
}
