package com.lexovian.currentsoftrade.client.renderer;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.client.model.BrigModel;
import com.lexovian.currentsoftrade.client.model.CargoBoatModel;
import com.lexovian.currentsoftrade.client.model.GalleonModel;
import com.lexovian.currentsoftrade.client.model.ShipMeshHelper;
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
import net.minecraft.client.model.object.banner.BannerFlagModel;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public class SloopRenderer<T extends AbstractBoat> extends EntityRenderer<T, SloopRenderState> {
    private static final Identifier SLOOP_TEXTURE   = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/sloop.png");
    private static final Identifier CORSAIR_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/corsair_sloop.png");
    private static final Identifier CARGO_TEXTURE   = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/cargo_boat.png");
    private static final Identifier TRADE_TEXTURE   = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/trade_boat.png");
    private static final Identifier BRIG_TEXTURE    = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/brig.png");
    private static final Identifier GALLEON_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/galleon.png");
    private static final Identifier TRAWL_NET_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/trawl_net.png");
    private static final Identifier COPPER_ARMOR_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/copper_hull_armor.png");

    private final SloopModel sloopModel;
    private final CargoBoatModel cargoModel;
    private final TradeBoatModel tradeModel;
    private final BrigModel brigModel;
    private final GalleonModel galleonModel;
    private final BannerFlagModel bannerFlagModel;
    private final SpriteGetter sprites;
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
        this.bannerFlagModel = new BannerFlagModel(context.bakeLayer(ModelLayers.STANDING_BANNER_FLAG));
        this.sprites = context.getSprites();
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

    private static int resolveModelKind(AbstractBoat entity) {
        if (entity instanceof GalleonEntity
                || (entity instanceof TradeBoatEntity t && t.isVoyageShip() && t.getVoyageShipClass() == 2)) return 4;
        if (entity instanceof BrigEntity
                || (entity instanceof TradeBoatEntity t && t.isVoyageShip() && t.getVoyageShipClass() == 1)) return 3;
        if (entity instanceof CargoBoatEntity) return 2;
        if ((entity instanceof TradeBoatEntity t && !t.isVoyageShip())
                || (entity instanceof SloopEntity s && s.isMerchantShip())) return 1;
        return 0;
    }

    @Override
    public SloopRenderState createRenderState() {
        return new SloopRenderState();
    }

    @Override
    public void extractRenderState(T entity, SloopRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        int kind = resolveModelKind(entity);
        state.modelKind = kind;
        state.texture = this.getTextureLocation(entity);
        state.yRot = entity.getYRot(partialTicks);
        state.hurtTime = (float) entity.getHurtTime() - partialTicks;
        state.damage = Math.max(0.0F, entity.getDamage() - partialTicks);
        state.hurtDir = entity.getHurtDir();

        float ageInTicks = (float) entity.tickCount + partialTicks;
        state.ageInTicks = ageInTicks;
        state.bannerPhase = ((float) Math.floorMod((long) entity.getX() * 7L + (long) entity.getY() * 9L + (long) entity.getZ() * 13L + entity.level().getGameTime(), 100L) + partialTicks) / 100.0F;

        float swayScale = (kind == 4) ? 0.65F : (kind == 2 ? 0.72F : (kind == 3 ? 0.90F : 1.0F));
        state.roll = Mth.sin(ageInTicks * 0.08F) * 1.5F * swayScale;
        state.pitch = Mth.cos(ageInTicks * 0.06F) * 1.0F * swayScale;

        boolean isThundering = entity.level().isThundering();
        boolean isRaining = entity.level().isRaining();
        float windSpeed = isThundering ? 0.22F : (isRaining ? 0.14F : 0.08F);
        float windAmp = isThundering ? 1.6F : (isRaining ? 1.0F : 0.55F);
        state.windAnim = Mth.sin(ageInTicks * windSpeed) * windAmp;
        state.tradePennantYRot = -0.35F + Mth.sin(ageInTicks * (windSpeed * 2.4F)) * 0.24F;
        state.tradePennantZRot = Mth.cos(ageInTicks * (windSpeed * 1.8F)) * 0.06F;

        float turnRate = entity.getYRot() - entity.yRotO;
        if (Math.abs(turnRate) > 0.05F) {
            state.helmWheelZRot = -Mth.clamp(turnRate * 0.3F, -1.5F, 1.5F);
        } else if (entity.getDeltaMovement().lengthSqr() > 0.001) {
            state.helmWheelZRot = Mth.sin(ageInTicks * 0.12F) * 0.15F;
        } else {
            state.helmWheelZRot = 0.0F;
        }

        state.isCorsair = (entity instanceof SloopEntity s && s.isCorsairShip());
        state.hasCopperHull = (entity instanceof SloopEntity s && s.hasCopperHull())
                || (entity instanceof TradeBoatEntity t && (t.hasCopperHull() || t.isSyncedDrydockReinforced()));
        state.hasBowLantern = (entity instanceof SloopEntity s && s.getBowLanternType() > 0)
                || (entity instanceof TradeBoatEntity t && t.getBowLanternType() > 0);
        state.hasSwivelHarpoon = (entity instanceof SloopEntity s && s.hasSwivelHarpoon())
                || (entity instanceof TradeBoatEntity t && t.hasSwivelHarpoon());
        state.swivelHarpoonYRot = -0.08F + Mth.sin(ageInTicks * 0.06F) * 0.10F;
        state.hasTrawlNet = (entity instanceof SloopEntity s && s.hasTrawlNet())
                || (entity instanceof TradeBoatEntity t && t.hasTrawlNet());
        state.trawlNetXRot = 1.12F + Mth.sin(ageInTicks * 0.12F) * 0.06F;

        int sailColorId = -1;
        int bowLantern = 0;
        int pennantColorId = -1;
        int figureheadType = 0;
        ItemStack banner = ItemStack.EMPTY;

        if (entity instanceof SloopEntity sloop) {
            sailColorId = sloop.getSailColor();
            bowLantern = sloop.getBowLanternType();
            figureheadType = sloop.getFigureheadType();
            banner = sloop.getBannerStack();
            if (banner.getItem() instanceof BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        } else if (entity instanceof TradeBoatEntity trade) {
            sailColorId = trade.getSailColor();
            bowLantern = trade.getBowLanternType();
            figureheadType = trade.getFigureheadType();
            banner = trade.getBannerStack();
            if (banner.getItem() instanceof BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        }

        state.sailColorId = sailColorId;
        state.bowLantern = bowLantern;
        state.pennantColorId = pennantColorId;
        state.figureheadType = figureheadType;
        state.bannerStack = banner;
        state.hasBanner = !banner.isEmpty();

        BlockPos mooredPos = getMooredPos(entity);
        if (mooredPos != null) {
            double ex = Mth.lerp(partialTicks, entity.xo, entity.getX());
            double ey = Mth.lerp(partialTicks, entity.yo, entity.getY());
            double ez = Mth.lerp(partialTicks, entity.zo, entity.getZ());

            float yawRad = state.yRot * Mth.DEG_TO_RAD;
            double sin = Mth.sin(yawRad);
            double cos = Mth.cos(yawRad);

            double bowLen   = (kind == 4) ? 5.20D : (kind == 2 ? 4.85D : (kind == 3 ? 4.55D : (kind == 1 ? 4.45D : 3.68D)));
            double sternLen = (kind == 4) ? 4.00D : (kind == 2 ? 3.80D : ((kind == 3 || kind == 1) ? 3.45D : 2.78D));

            double bowX = -sin * bowLen;
            double bowY = (kind == 4) ? 1.75D : (kind == 2 ? 1.38D : (kind == 3 ? 1.48D : (kind == 1 ? 1.38D : 1.32D)));
            double bowZ =  cos * bowLen;
            double sternX =  sin * sternLen;
            double sternY = (kind == 4) ? 2.15D : (kind == 2 ? 1.50D : ((kind == 3 || kind == 1) ? 1.38D : 1.32D));
            double sternZ = -cos * sternLen;

            double endX = (mooredPos.getX() + 0.5D) - ex;
            double endY = (mooredPos.getY() + 0.54D) - ey;
            double endZ = (mooredPos.getZ() + 0.5D) - ez;

            double bowDistSq = (endX - bowX) * (endX - bowX) + (endZ - bowZ) * (endZ - bowZ);
            double sternDistSq = (endX - sternX) * (endX - sternX) + (endZ - sternZ) * (endZ - sternZ);

            double startX = (sternDistSq + 1.5D < bowDistSq) ? sternX : bowX;
            double startY = (sternDistSq + 1.5D < bowDistSq) ? sternY : bowY;
            double startZ = (sternDistSq + 1.5D < bowDistSq) ? sternZ : bowZ;

            BlockPos startLightPos = BlockPos.containing(ex + startX, ey + startY, ez + startZ);
            state.hasMooringLead = true;
            state.mooringStartX = startX;
            state.mooringStartY = startY;
            state.mooringStartZ = startZ;
            state.mooringDx = (float) (endX - startX);
            state.mooringDy = (float) (endY - startY);
            state.mooringDz = (float) (endZ - startZ);
            state.mooringShipBL = entity.level().getBrightness(LightLayer.BLOCK, startLightPos);
            state.mooringBollardBL = entity.level().getBrightness(LightLayer.BLOCK, mooredPos);
            state.mooringShipSL = entity.level().getBrightness(LightLayer.SKY, startLightPos);
            state.mooringBollardSL = entity.level().getBrightness(LightLayer.SKY, mooredPos);
        } else {
            state.hasMooringLead = false;
        }
    }

    @org.jetbrains.annotations.Nullable
    private static BlockPos getMooredPos(AbstractBoat entity) {
        if (entity instanceof SloopEntity s) return s.getMooredPos();
        if (entity instanceof TradeBoatEntity t) return t.getMooredPos();
        return null;
    }

    @Override
    protected AABB getBoundingBoxForCulling(AbstractBoat entity) {
        int kind = resolveModelKind(entity);
        double horiz = (kind == 4) ? 14.5 : (kind == 2 ? 13.0 : (kind == 3 ? 12.0 : 10.0));
        double top   = (kind == 4) ? 26.0 : (kind == 2 ? 24.0 : (kind == 3 ? 22.0 : 20.0));
        AABB box = new AABB(
                entity.getX() - horiz, entity.getY() - 3.0, entity.getZ() - horiz,
                entity.getX() + horiz, entity.getY() + top, entity.getZ() + horiz
        );
        BlockPos mooredPos = getMooredPos(entity);
        if (mooredPos != null) {
            box = box.minmax(new AABB(mooredPos).inflate(1.5));
        }
        return box;
    }

    @Override
    public void submit(SloopRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.translate(0.0, 0.22, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));

        if (state.hurtTime > 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(state.hurtTime) * state.hurtTime * state.damage / 25.0F * (float) state.hurtDir));
        }

        poseStack.mulPose(Axis.ZP.rotationDegrees(state.roll));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.pitch));
        poseStack.scale(-2.4F, -2.4F, 2.4F);

        final int kind = state.modelKind;
        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(state.texture), (pose, buffer) -> {
            PoseStack renderPose = new PoseStack();
            renderPose.last().set(pose);
            switch (kind) {
                case 4 -> { this.galleonModel.setupAnim(state); this.galleonModel.renderCustomShip(state, renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY); }
                case 3 -> { this.brigModel.setupAnim(state);    this.brigModel.renderCustomShip(state, renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY); }
                case 2 -> { this.cargoModel.setupAnim(state);   this.cargoModel.renderCustomShip(state, renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY); }
                case 1 -> { this.tradeModel.setupAnim(state);   this.tradeModel.renderCustomShip(state, renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY); }
                default -> { this.sloopModel.setupAnim(state);  this.sloopModel.renderCustomShip(state, renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY); }
            }
        });

        if (state.hasCopperHull) {
            final ShipMeshHelper.HullStation[] armorStations = switch (kind) {
                case 4 -> GalleonModel.HULL_STATIONS;
                case 3 -> BrigModel.HULL_STATIONS;
                case 2 -> CargoBoatModel.HULL_STATIONS;
                case 1 -> TradeBoatModel.HULL_STATIONS;
                default -> SloopModel.HULL_STATIONS;
            };
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(COPPER_ARMOR_TEXTURE), (pose, buffer) -> {
                PoseStack renderPose = new PoseStack();
                renderPose.last().set(pose);
                ShipMeshHelper.renderLoftedCopperArmor(renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY, armorStations);
            });
        }

        if (state.hasTrawlNet) {
            poseStack.pushPose();
            if (kind == 4) poseStack.translate(0.0F, 0.0F, 4.8F / 16.0F);
            else if (kind == 2) poseStack.translate(0.0F, 0.0F, 3.2F / 16.0F);
            else if (kind == 3 || kind == 1) poseStack.translate(0.0F, 0.0F, 1.2F / 16.0F);
            else poseStack.translate(0.0F, 0.0F, -3.2F / 16.0F);
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TRAWL_NET_TEXTURE), (pose, buffer) -> {
                PoseStack renderPose = new PoseStack();
                renderPose.last().set(pose);
                this.trawlNetBag.xRot = state.trawlNetXRot;
                this.trawlNetRoot.render(renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            });
            poseStack.popPose();
        }

        if (!state.bannerStack.isEmpty() && state.bannerStack.getItem() instanceof BannerItem bannerItem) {
            poseStack.pushPose();
            float bannerY = (kind == 4) ? (-23.6F / 16.0F) : ((kind == 2 || kind == 1) ? (-16.1F / 16.0F) : (kind == 3 ? (-14.8F / 16.0F) : (-14.0F / 16.0F)));
            float bannerZ = (kind == 4) ? (29.15F / 16.0F) : (kind == 2 ? (26.10F / 16.0F) : ((kind == 3 || kind == 1) ? (24.05F / 16.0F) : (19.65F / 16.0F)));
            poseStack.translate(0.0F, bannerY, bannerZ);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(0.38F, 0.38F, 0.38F);
            poseStack.translate(0.0F, 44.0F / 16.0F, 0.0F);

            BannerPatternLayers patterns = state.bannerStack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            submitNodeCollector.submitModel(
                    this.bannerFlagModel,
                    state.bannerPhase,
                    poseStack,
                    state.lightCoords,
                    OverlayTexture.NO_OVERLAY,
                    -1,
                    Sheets.BANNER_BASE,
                    this.sprites,
                    0,
                    null
            );
            BannerRenderer.submitPatterns(
                    this.sprites,
                    poseStack,
                    submitNodeCollector,
                    state.lightCoords,
                    OverlayTexture.NO_OVERLAY,
                    this.bannerFlagModel,
                    state.bannerPhase,
                    true,
                    bannerItem.getColor(),
                    patterns,
                    null
            );
            poseStack.popPose();
        }

        poseStack.popPose();

        if (state.hasMooringLead) {
            poseStack.pushPose();
            poseStack.translate(state.mooringStartX, state.mooringStartY, state.mooringStartZ);
            final float dx = state.mooringDx;
            final float dy = state.mooringDy;
            final float dz = state.mooringDz;
            final float horizSq = dx * dx + dz * dz;
            final float inv = (horizSq > 1.0E-4F) ? (Mth.invSqrt(horizSq) * 0.025F / 2.0F) : 0.0125F;
            final float xOff = dz * inv;
            final float zOff = dx * inv;
            final int shipBL = state.mooringShipBL;
            final int bollardBL = state.mooringBollardBL;
            final int shipSL = state.mooringShipSL;
            final int bollardSL = state.mooringBollardSL;
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.leash(), (pose, buf) -> {
                Matrix4f mat = pose.pose();
                for (int s = 0; s <= 24; s++) {
                    addLeashVertexPair(buf, mat, dx, dy, dz, shipBL, bollardBL, shipSL, bollardSL, 0.025F, 0.025F, xOff, zOff, s, false);
                }
                for (int s = 24; s >= 0; s--) {
                    addLeashVertexPair(buf, mat, dx, dy, dz, shipBL, bollardBL, shipSL, bollardSL, 0.025F, 0.0F, xOff, zOff, s, true);
                }
            });
            poseStack.popPose();
        }

        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    private static void addLeashVertexPair(VertexConsumer buf, Matrix4f mat,
                                           float dx, float dy, float dz,
                                           int shipBL, int bollardBL, int shipSL, int bollardSL,
                                           float yOff1, float yOff2, float xOff, float zOff,
                                           int seg, boolean reverse) {
        float t = (float) seg / 24.0F;
        int bl = (int) Mth.lerp(t, (float) shipBL, (float) bollardBL);
        int sl = (int) Mth.lerp(t, (float) shipSL, (float) bollardSL);
        int light = (bl << 4) | (sl << 20);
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
    protected boolean shouldShowName(T entity, double distanceToCameraSq) {
        return false;
    }

    public Identifier getTextureLocation(T entity) {
        if (entity instanceof GalleonEntity) return GALLEON_TEXTURE;
        if (entity instanceof BrigEntity) return BRIG_TEXTURE;
        if (entity instanceof CargoBoatEntity) return CARGO_TEXTURE;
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
