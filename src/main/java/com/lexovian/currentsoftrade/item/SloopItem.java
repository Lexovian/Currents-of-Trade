package com.lexovian.currentsoftrade.item;

import com.lexovian.currentsoftrade.entity.SloopEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SloopItem extends Item {

    public SloopItem(Properties properties) {
        super(properties);
    }

    protected SloopEntity createShipEntity(Level level, double x, double y, double z) {
        return new SloopEntity(level, x, y, z);
    }

    protected String getDescTranslationKey() {
        return "item.currents_of_trade.sloop.desc";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        HitResult hitresult = getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);

        if (hitresult.getType() == HitResult.Type.MISS) {
            return InteractionResultHolder.pass(itemstack);
        }
        if (hitresult.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(itemstack);
        }

        Vec3 clickLoc = hitresult.getLocation();
        Vec3 playerPos = player.position();
        Vec3 viewVec = player.getViewVector(1.0F);
        Vec3 horizView = new Vec3(viewVec.x, 0.0, viewVec.z);
        if (horizView.lengthSqr() < 1e-4) {
            horizView = Vec3.directionFromRotation(0.0F, player.getYRot());
        }
        horizView = horizView.normalize();

        double spawnX = clickLoc.x;
        double spawnZ = clickLoc.z;
        double distToPlayer = Math.sqrt((spawnX - playerPos.x) * (spawnX - playerPos.x) + (spawnZ - playerPos.z) * (spawnZ - playerPos.z));
        if (distToPlayer < 3.2) {
            double pushDist = 3.2 - distToPlayer;
            spawnX += horizView.x * pushDist;
            spawnZ += horizView.z * pushDist;
        }

        // Block other entities from occupying the exact click point
        List<Entity> nearby = level.getEntities(player,
                player.getBoundingBox().expandTowards(player.getViewVector(1.0F).scale(5.0)).inflate(1.0),
                EntitySelector.NO_SPECTATORS.and(Entity::isPickable));
        for (Entity entity : nearby) {
            AABB aabb = entity.getBoundingBox().inflate(entity.getPickRadius());
            if (aabb.contains(player.getEyePosition())) {
                return InteractionResultHolder.pass(itemstack);
            }
        }

        if (!level.isClientSide) {
            BlockPos spawnBlock = BlockPos.containing(spawnX, clickLoc.y, spawnZ);
            boolean waterNearby = level.getFluidState(spawnBlock).is(FluidTags.WATER)
                    || level.getFluidState(spawnBlock.below()).is(FluidTags.WATER)
                    || level.getFluidState(spawnBlock.above()).is(FluidTags.WATER);

            if (!waterNearby) {
                BlockPos clickedBlock = ((BlockHitResult) hitresult).getBlockPos();
                waterNearby = level.getFluidState(clickedBlock).is(FluidTags.WATER)
                        || level.getFluidState(clickedBlock.below()).is(FluidTags.WATER)
                        || level.getFluidState(clickedBlock.above()).is(FluidTags.WATER);
                if (!waterNearby) {
                    player.displayClientMessage(
                            Component.translatable("message.currents_of_trade.sloop_needs_water"), true);
                    return InteractionResultHolder.fail(itemstack);
                }
                spawnX = clickLoc.x;
                spawnZ = clickLoc.z;
            }

            // Spawn the sloop at the water surface (offset up slightly so it floats cleanly)
            SloopEntity sloop = this.createShipEntity(level, spawnX, clickLoc.y + 0.1, spawnZ);
            sloop.setYRot(player.getYRot());
            sloop.loadUpgradesFromStack(itemstack);

            level.addFreshEntity(sloop);
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && serverPlayer.getServer() != null) {
                net.minecraft.advancements.AdvancementHolder adv = serverPlayer.getServer().getAdvancements()
                        .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.lexovian.currentsoftrade.CurrentsofTrade.MODID, "fair_winds"));
                if (adv != null) {
                    for (String criterion : adv.value().criteria().keySet()) {
                        serverPlayer.getAdvancements().award(adv, criterion);
                    }
                }
            }
            level.gameEvent(player, GameEvent.ENTITY_PLACE, new Vec3(spawnX, clickLoc.y, spawnZ));
            level.playSound(null, sloop.getX(), sloop.getY(), sloop.getZ(),
                    SoundEvents.BOAT_PADDLE_WATER, SoundSource.BLOCKS, 1.0F, 1.0F);

            if (!player.getAbilities().instabuild) {
                itemstack.shrink(1);
            }
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(itemstack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.add(Component.translatable(this.getDescTranslationKey()));
        net.minecraft.world.item.component.CustomData customData =
                stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null) {
            net.minecraft.nbt.CompoundTag tag = customData.copyTag();
            if (tag.contains("SailColor") && tag.getInt("SailColor") >= 0) {
                net.minecraft.world.item.DyeColor color = net.minecraft.world.item.DyeColor.byId(tag.getInt("SailColor"));
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.sloop_sail_color",
                        Component.translatable("color.minecraft." + color.getName())));
            }
            if (tag.contains("BannerItem")) {
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.sloop_banner"));
            }
            if (tag.contains("BowLanternType") && tag.getInt("BowLanternType") > 0) {
                int lType = tag.getInt("BowLanternType");
                Component lName = Component.translatable(lType == 2 ? "block.minecraft.soul_lantern" : "block.minecraft.lantern");
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.sloop_lantern", lName));
            }
            if (tag.getBoolean("CopperHull")) {
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.sloop_copper_hull"));
            }
            if (tag.getBoolean("SwivelHarpoon")) {
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.ship_swivel_harpoon"));
            }
            if (tag.getBoolean("TrawlNet")) {
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.ship_trawl_net"));
            }
            int fig = tag.getInt("FigureheadType");
            if (fig > 0) {
                tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.ship_figurehead_" + fig));
            }
        }
        tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.sloop_customize_hint"));
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
    }
}
