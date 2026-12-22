package com.lexovian.currentsoftrade.client.renderer;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.client.model.BrigModel;
import com.lexovian.currentsoftrade.client.model.CargoBoatModel;
import com.lexovian.currentsoftrade.client.model.GalleonModel;
import com.lexovian.currentsoftrade.client.model.SloopModel;
import com.lexovian.currentsoftrade.client.model.TradeBoatModel;
import com.lexovian.currentsoftrade.entity.BrigEntity;
import com.lexovian.currentsoftrade.entity.CargoBoatEntity;
import com.lexovian.currentsoftrade.entity.GalleonEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public class SloopRenderer extends EntityRenderer<Boat> {
    private static final ResourceLocation SLOOP_TEXTURE   = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/sloop.png");
    private static final ResourceLocation CORSAIR_TEXTURE = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/corsair_sloop.png");
    private static final ResourceLocation CARGO_TEXTURE   = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/cargo_boat.png");
    private static final ResourceLocation TRADE_TEXTURE   = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/trade_boat.png");
    private static final ResourceLocation BRIG_TEXTURE    = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/brig.png");
    private static final ResourceLocation GALLEON_TEXTURE = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/galleon.png");
    private static final ResourceLocation TRAWL_NET_TEXTURE = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/trawl_net.png");
    private static final ResourceLocation COPPER_ARMOR_TEXTURE = ResourceLocation.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/copper_hull_armor.png");

    private final SloopModel sloopModel;
    private final CargoBoatModel cargoModel;
    private final TradeBoatModel tradeModel;
    private final BrigModel brigModel;
    private final GalleonModel galleonModel;
    private final ModelPart bannerFlag;
    private final ModelPart trawlNetRoot;
    private final ModelPart trawlNetBag;

    public SloopRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.2F;
        this.sloopModel = new SloopModel(context.bakeLayer(SloopModel.LAYER_LOCATION));
        this.cargoModel = new CargoBoatModel(context.bakeLayer(CargoBoatModel.LAYER_LOCATION));
        this.tradeModel = new TradeBoatModel(context.bakeLayer(TradeBoatModel.LAYER_LOCATION));
        this.brigModel = new BrigModel(context.bakeLayer(BrigModel.LAYER_LOCATION));
        this.galleonModel = new GalleonModel(context.bakeLayer(GalleonModel.LAYER_LOCATION));
        this.bannerFlag = context.bakeLayer(ModelLayers.BANNER).getChild("flag");
        this.trawlNetRoot = createTrawlNetLayer().bakeRoot();
        this.trawlNetBag = this.trawlNetRoot.getChild("net_bag");
    }

    private static net.minecraft.client.model.geom.builders.LayerDefinition createTrawlNetLayer() {
        var mesh = new net.minecraft.client.model.geom.builders.MeshDefinition();
        var root = mesh.getRoot();
        root.addOrReplaceChild("davits",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.6F, -0.5F, -0.4F, 0.55F, 0.55F, 5.2F)
                        .texOffs(0, 0).addBox( 4.05F, -0.5F, -0.4F, 0.55F, 0.55F, 5.2F)
                        .texOffs(0, 0).addBox(-5.1F, -0.6F, 4.3F, 10.2F, 0.65F, 0.65F),
                net.minecraft.client.model.geom.PartPose.offset(0.0F, -3.8F, 21.6F));
        root.addOrReplaceChild("net_bag",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create()
                        .texOffs(0, 16).addBox(-4.2F, -0.2F, -0.35F, 0.9F, 0.6F, 0.65F)
                        .texOffs(0, 16).addBox(-2.2F, -0.2F, -0.35F, 0.9F, 0.6F, 0.65F)
                        .texOffs(0, 16).addBox(-0.45F, -0.2F, -0.35F, 0.9F, 0.6F, 0.65F)
                        .texOffs(0, 16).addBox( 1.3F, -0.2F, -0.35F, 0.9F, 0.6F, 0.65F)
                        .texOffs(0, 16).addBox( 3.3F, -0.2F, -0.35F, 0.9F, 0.6F, 0.65F)
                        .texOffs(32, 16).addBox(-4.35F, 0.0F, -0.15F, 0.35F, 9.6F, 0.35F)
                        .texOffs(32, 16).addBox( 4.00F, 0.0F, -0.15F, 0.35F, 9.6F, 0.35F)
                        .texOffs(0, 24).addBox(-4.2F, 0.2F,  0.1F, 8.4F, 9.4F, 0.15F)
                        .texOffs(0, 24).addBox(-3.6F, 0.8F, -1.8F, 7.2F, 8.8F, 0.15F)
                        .texOffs(0, 24).addBox(-4.2F, 0.4F, -1.7F, 0.15F, 9.0F, 1.8F)
                        .texOffs(0, 24).addBox( 4.05F, 0.4F, -1.7F, 0.15F, 9.0F, 1.8F)
                        .texOffs(0, 24).addBox(-2.5F, 9.4F, -1.5F, 5.0F, 3.0F, 1.5F),
                net.minecraft.client.model.geom.PartPose.offsetAndRotation(0.0F, -3.7F, 26.2F, 1.12F, 0.0F, 0.0F));
        return net.minecraft.client.model.geom.builders.LayerDefinition.create(mesh, 64, 64);
    }

    private static boolean isGalleonModel(Boat entity) {
        return entity instanceof GalleonEntity
                || (entity instanceof TradeBoatEntity t && t.isVoyageShip() && t.getVoyageShipClass() == 2);
    }

    private static boolean isBrigModel(Boat entity) {
        return entity instanceof BrigEntity
                || (entity instanceof TradeBoatEntity t && t.isVoyageShip() && t.getVoyageShipClass() == 1);
    }

    private static boolean isCargoModel(Boat entity) {
        return entity instanceof CargoBoatEntity;
    }

    private static boolean isTradeModel(Boat entity) {
        if (entity instanceof CargoBoatEntity || entity instanceof BrigEntity || entity instanceof GalleonEntity) return false;
        if (entity instanceof TradeBoatEntity trade && !trade.isVoyageShip()) return true;
        return entity instanceof SloopEntity sloop && sloop.isMerchantShip();
    }

    @Override
    public boolean shouldRender(Boat entity, Frustum camera, double camX, double camY, double camZ) {
        if (!entity.shouldRender(camX, camY, camZ)) {
            return false;
        }
        double distSq = entity.distanceToSqr(camX, camY, camZ);
        if (distSq < 1296.0) {
            return true;
        }
        double horiz = isGalleonModel(entity) ? 14.5 : (isCargoModel(entity) ? 13.0 : (isBrigModel(entity) ? 12.0 : 10.0));
        double top   = isGalleonModel(entity) ? 26.0 : (isCargoModel(entity) ? 24.0 : (isBrigModel(entity) ? 22.0 : 20.0));
        AABB cullingBox = new AABB(
                entity.getX() - horiz, entity.getY() - 3.0, entity.getZ() - horiz,
                entity.getX() + horiz, entity.getY() + top, entity.getZ() + horiz
        );
        BlockPos mooredPos = getMooredPos(entity);
        if (mooredPos != null) {
            cullingBox = cullingBox.minmax(new AABB(mooredPos).inflate(1.5));
        }
        return camera.isVisible(cullingBox);
    }

    @Override
    public void render(Boat entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0, 0.22, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - entityYaw));

        float hurtTime = (float) entity.getHurtTime() - partialTicks;
        float damage = entity.getDamage() - partialTicks;
        if (damage < 0.0F) damage = 0.0F;
        if (hurtTime > 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(hurtTime) * hurtTime * damage / 25.0F * (float) entity.getHurtDir()));
        }

        boolean galleon = isGalleonModel(entity);
        boolean brig = isBrigModel(entity);
        boolean cargo = isCargoModel(entity);
        boolean trade = isTradeModel(entity);

        float ageInTicks = (float) entity.tickCount + partialTicks;
        float swayScale = galleon ? 0.65F : (cargo ? 0.72F : (brig ? 0.90F : 1.0F));
        float roll = Mth.sin(ageInTicks * 0.08F) * 1.5F * swayScale;
        float pitch = Mth.cos(ageInTicks * 0.06F) * 1.0F * swayScale;
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

        poseStack.scale(-2.4F, -2.4F, 2.4F);

        ResourceLocation tex = this.getTextureLocation(entity);
        if (galleon) {
            this.galleonModel.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            VertexConsumer vc = buffer.getBuffer(this.galleonModel.renderType(tex));
            this.galleonModel.renderCustomShip(entity, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        } else if (brig) {
            this.brigModel.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            VertexConsumer vc = buffer.getBuffer(this.brigModel.renderType(tex));
            this.brigModel.renderCustomShip(entity, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        } else if (cargo) {
            this.cargoModel.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            VertexConsumer vc = buffer.getBuffer(this.cargoModel.renderType(tex));
            this.cargoModel.renderCustomShip(entity, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        } else if (trade) {
            this.tradeModel.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            VertexConsumer vc = buffer.getBuffer(this.tradeModel.renderType(tex));
            this.tradeModel.renderCustomShip(entity, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        } else {
            this.sloopModel.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            VertexConsumer vc = buffer.getBuffer(this.sloopModel.renderType(tex));
            this.sloopModel.renderCustomShip(entity, poseStack, vc, packedLight, OverlayTexture.NO_OVERLAY);
        }

        // Visible 3D Cut-Copper Hull Plating overlay across ALL 5 sculpted ship classes!
        boolean hasCopperArmor = (entity instanceof SloopEntity s && s.hasCopperHull())
                || (entity instanceof TradeBoatEntity t && (t.hasCopperHull() || t.isSyncedDrydockReinforced()));
        if (hasCopperArmor) {
            VertexConsumer copperBuf = buffer.getBuffer(RenderType.entityCutoutNoCull(COPPER_ARMOR_TEXTURE));
            com.lexovian.currentsoftrade.client.model.ShipMeshHelper.HullStation[] armorStations = galleon ? GalleonModel.HULL_STATIONS
                    : (brig ? BrigModel.HULL_STATIONS
                    : (cargo ? CargoBoatModel.HULL_STATIONS
                    : (trade ? TradeBoatModel.HULL_STATIONS : SloopModel.HULL_STATIONS)));
            com.lexovian.currentsoftrade.client.model.ShipMeshHelper.renderLoftedCopperArmor(
                    poseStack, copperBuf, packedLight, OverlayTexture.NO_OVERLAY, armorStations);
        }

        // Dedicated transparent open-weave Shipboard Trawl Net trailing off the stern
        boolean hasTrawlNet = (entity instanceof SloopEntity s && s.hasTrawlNet())
                || (entity instanceof TradeBoatEntity t && t.hasTrawlNet());
        if (hasTrawlNet) {
            poseStack.pushPose();
            if (galleon) {
                poseStack.translate(0.0F, 0.0F, 4.8F / 16.0F);
            } else if (cargo) {
                poseStack.translate(0.0F, 0.0F, 3.2F / 16.0F);
            } else if (brig || trade) {
                poseStack.translate(0.0F, 0.0F, 1.2F / 16.0F);
            } else {
                poseStack.translate(0.0F, 0.0F, -3.2F / 16.0F);
            }
            this.trawlNetBag.xRot = 1.12F + Mth.sin(ageInTicks * 0.12F) * 0.06F;
            VertexConsumer netBuf = buffer.getBuffer(RenderType.entityCutoutNoCull(TRAWL_NET_TEXTURE));
            this.trawlNetRoot.render(poseStack, netBuf, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            poseStack.popPose();
        }

        // Pure cloth Heraldic Banner mounted on the stern crest
        ItemStack bannerStack = ItemStack.EMPTY;
        if (entity instanceof SloopEntity sloop && !sloop.getBannerStack().isEmpty()) {
            bannerStack = sloop.getBannerStack();
        } else if (entity instanceof TradeBoatEntity tradeEnt && !tradeEnt.getBannerStack().isEmpty()) {
            bannerStack = tradeEnt.getBannerStack();
        }

        if (!bannerStack.isEmpty() && bannerStack.getItem() instanceof BannerItem bannerItem) {
            poseStack.pushPose();
            float bannerY = galleon ? (-23.6F / 16.0F) : (cargo || trade ? (-16.1F / 16.0F) : (brig ? (-14.8F / 16.0F) : (-14.0F / 16.0F)));
            float bannerZ = galleon ? (29.15F / 16.0F) : (cargo ? (26.10F / 16.0F) : (brig || trade ? (24.05F / 16.0F) : (19.65F / 16.0F)));
            poseStack.translate(0.0F, bannerY, bannerZ);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(0.38F, 0.38F, 0.38F);

            this.bannerFlag.x = 0.0F;
            this.bannerFlag.y = 0.0F;
            this.bannerFlag.z = 0.0F;
            this.bannerFlag.xRot = -0.05F - Mth.sin(ageInTicks * 0.10F) * 0.04F;
            this.bannerFlag.yRot = 0.0F;
            this.bannerFlag.zRot = 0.0F;

            BannerPatternLayers patterns = bannerStack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            BannerRenderer.renderPatterns(
                    poseStack,
                    buffer,
                    packedLight,
                    OverlayTexture.NO_OVERLAY,
                    this.bannerFlag,
                    ModelBakery.BANNER_BASE,
                    true,
                    bannerItem.getColor(),
                    patterns
            );
            poseStack.popPose();
        }

        poseStack.popPose();

        BlockPos mooredPos = getMooredPos(entity);
        if (mooredPos != null) {
            renderMooringLead(entity, mooredPos, entityYaw, partialTicks, poseStack, buffer);
        }

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @org.jetbrains.annotations.Nullable
    private static BlockPos getMooredPos(Boat entity) {
        if (entity instanceof SloopEntity s) return s.getMooredPos();
        if (entity instanceof TradeBoatEntity t) return t.getMooredPos();
        return null;
    }

    private static void renderMooringLead(Boat entity, BlockPos bollardPos, float entityYaw, float partialTicks,
                                          PoseStack poseStack, MultiBufferSource buffer) {
        double ex = Mth.lerp(partialTicks, entity.xo, entity.getX());
        double ey = Mth.lerp(partialTicks, entity.yo, entity.getY());
        double ez = Mth.lerp(partialTicks, entity.zo, entity.getZ());

        float yawRad = entityYaw * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yawRad);
        double cos = Mth.cos(yawRad);

        boolean galleon = isGalleonModel(entity);
        boolean brig = isBrigModel(entity);
        boolean cargo = isCargoModel(entity);
        boolean trade = isTradeModel(entity);
        double bowLen   = galleon ? 5.20D : (cargo ? 4.85D : (brig ? 4.55D : (trade ? 4.45D : 3.68D)));
        double sternLen = galleon ? 4.00D : (cargo ? 3.80D : (brig || trade ? 3.45D : 2.78D));

        double bowX = -sin * bowLen;
        double bowY = galleon ? 1.75D : (cargo ? 1.38D : (brig ? 1.48D : (trade ? 1.38D : 1.32D)));
        double bowZ =  cos * bowLen;

        double sternX =  sin * sternLen;
        double sternY = galleon ? 2.15D : (cargo ? 1.50D : (brig || trade ? 1.38D : 1.32D));
        double sternZ = -cos * sternLen;

        double endX = (bollardPos.getX() + 0.5D) - ex;
        double endY = (bollardPos.getY() + 0.54D) - ey;
        double endZ = (bollardPos.getZ() + 0.5D) - ez;

        double bowDistSq = (endX - bowX) * (endX - bowX) + (endZ - bowZ) * (endZ - bowZ);
        double sternDistSq = (endX - sternX) * (endX - sternX) + (endZ - sternZ) * (endZ - sternZ);

        double startX = (sternDistSq + 1.5D < bowDistSq) ? sternX : bowX;
        double startY = (sternDistSq + 1.5D < bowDistSq) ? sternY : bowY;
        double startZ = (sternDistSq + 1.5D < bowDistSq) ? sternZ : bowZ;

        poseStack.pushPose();
        poseStack.translate(startX, startY, startZ);

        float dx = (float) (endX - startX);
        float dy = (float) (endY - startY);
        float dz = (float) (endZ - startZ);
        float horizSq = dx * dx + dz * dz;
        float inv = (horizSq > 1.0E-4F) ? (Mth.invSqrt(horizSq) * 0.025F / 2.0F) : 0.0125F;
        float xOff = dz * inv;
        float zOff = dx * inv;

        BlockPos startLightPos = BlockPos.containing(ex + startX, ey + startY, ez + startZ);
        int shipBL = entity.level().getBrightness(LightLayer.BLOCK, startLightPos);
        int bollardBL = entity.level().getBrightness(LightLayer.BLOCK, bollardPos);
        int shipSL = entity.level().getBrightness(LightLayer.SKY, startLightPos);
        int bollardSL = entity.level().getBrightness(LightLayer.SKY, bollardPos);

        VertexConsumer leashBuf = buffer.getBuffer(RenderType.leash());
        Matrix4f mat = poseStack.last().pose();

        for (int s = 0; s <= 24; s++) {
            addLeashVertexPair(leashBuf, mat, dx, dy, dz, shipBL, bollardBL, shipSL, bollardSL, 0.025F, 0.025F, xOff, zOff, s, false);
        }
        for (int s = 24; s >= 0; s--) {
            addLeashVertexPair(leashBuf, mat, dx, dy, dz, shipBL, bollardBL, shipSL, bollardSL, 0.025F, 0.0F, xOff, zOff, s, true);
        }

        poseStack.popPose();
    }

    private static void addLeashVertexPair(VertexConsumer buf, Matrix4f mat,
                                           float dx, float dy, float dz,
                                           int shipBL, int bollardBL, int shipSL, int bollardSL,
                                           float yOff1, float yOff2, float xOff, float zOff,
                                           int seg, boolean reverse) {
        float t = (float) seg / 24.0F;
        int bl = (int) Mth.lerp(t, (float) shipBL, (float) bollardBL);
        int sl = (int) Mth.lerp(t, (float) shipSL, (float) bollardSL);
        int light = LightTexture.pack(bl, sl);
        float shade = seg % 2 == (reverse ? 1 : 0) ? 0.7F : 1.0F;
        float r = 0.5F * shade;
        float g = 0.4F * shade;
        float b = 0.3F * shade;
        float x = dx * t;
        float horizDist = Mth.sqrt(dx * dx + dz * dz);
        float sag = Mth.sin(t * Mth.PI) * Math.min(0.45F, horizDist * 0.06F);
        float y = (dy > 0.0F ? dy * t * t : dy - dy * (1.0F - t) * (1.0F - t)) - sag;
        float z = dz * t;
        buf.addVertex(mat, x - xOff, y + yOff2, z + zOff).setColor(r, g, b, 1.0F).setLight(light);
        buf.addVertex(mat, x + xOff, y + yOff1 - yOff2, z - zOff).setColor(r, g, b, 1.0F).setLight(light);
    }

    @Override
    protected boolean shouldShowName(Boat entity) {
        return false;
    }

    @Override
    public ResourceLocation getTextureLocation(Boat entity) {
        if (entity instanceof GalleonEntity) {
            return GALLEON_TEXTURE;
        }
        if (entity instanceof BrigEntity) {
            return BRIG_TEXTURE;
        }
        if (entity instanceof CargoBoatEntity) {
            return CARGO_TEXTURE;
        }
        if (entity instanceof TradeBoatEntity trade) {
            if (trade.isVoyageShip()) {
                return switch (trade.getVoyageShipClass()) {
                    case 1 -> BRIG_TEXTURE;
                    case 2 -> GALLEON_TEXTURE;
                    default -> SLOOP_TEXTURE;
                };
            }
            return TRADE_TEXTURE;
        }
        if (entity instanceof SloopEntity sloop) {
            if (sloop.isMerchantShip()) return TRADE_TEXTURE;
            if (sloop.isCorsairShip()) return CORSAIR_TEXTURE;
        }
        return SLOOP_TEXTURE;
    }
}
