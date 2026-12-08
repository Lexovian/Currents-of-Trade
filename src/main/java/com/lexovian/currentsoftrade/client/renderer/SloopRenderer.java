package com.lexovian.currentsoftrade.client.renderer;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.client.model.SloopModel;
import com.lexovian.currentsoftrade.entity.CargoBoatEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.Model;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

public class SloopRenderer<T extends AbstractBoat> extends EntityRenderer<T, SloopRenderState> {
    private static final Identifier SLOOP_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/sloop.png");
    private static final Identifier CARGO_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/cargo_boat.png");
    private static final Identifier TRADE_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/trade_boat.png");
    private static final Identifier TRAWL_NET_TEXTURE = Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/entity/ship/trawl_net.png");

    private final SloopModel model;
    private final BannerFlagModel bannerFlagModel;
    private final SpriteGetter sprites;
    private final ModelPart trawlNetRoot;
    private final ModelPart trawlNetBag;

    public SloopRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 1.2F;
        this.model = new SloopModel(context.bakeLayer(SloopModel.LAYER_LOCATION));
        // Bake ONLY the pure cloth "flag" child of the Banner model (excluding "pole" and "bar" so no stick ever shows)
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
                        .texOffs(0, 24).addBox(-4.2F, 0.2F,  0.1F, 8.4F, 9.4F, 0.25F)
                        .texOffs(0, 24).addBox(-3.6F, 0.8F, -1.8F, 7.2F, 8.8F, 0.25F)
                        .texOffs(0, 24).addBox(-4.2F, 0.4F, -1.7F, 0.25F, 9.0F, 1.8F)
                        .texOffs(0, 24).addBox( 3.95F, 0.4F, -1.7F, 0.25F, 9.0F, 1.8F)
                        .texOffs(0, 24).addBox(-2.5F, 9.4F, -1.5F, 5.0F, 3.0F, 1.5F),
                net.minecraft.client.model.geom.PartPose.offsetAndRotation(0.0F, -3.7F, 26.2F, 1.12F, 0.0F, 0.0F));
        return net.minecraft.client.model.geom.builders.LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public SloopRenderState createRenderState() {
        return new SloopRenderState();
    }

    @Override
    public void extractRenderState(T entity, SloopRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.texture = this.getTextureLocation(entity);
        state.yRot = entity.getYRot(partialTicks);
        float hurtTime = (float) entity.getHurtTime() - partialTicks;
        float damage = entity.getDamage() - partialTicks;
        state.hurtTime = hurtTime;
        state.damage = Math.max(0.0F, damage);
        state.hurtDir = entity.getHurtDir();

        float ageInTicks = (float) entity.tickCount + partialTicks;
        state.ageInTicks = ageInTicks;
        state.bannerPhase = ((float) Math.floorMod((long) entity.getX() * 7L + (long) entity.getY() * 9L + (long) entity.getZ() * 13L + entity.level().getGameTime(), 100L) + partialTicks) / 100.0F;
        state.roll = Mth.sin(ageInTicks * 0.08F) * 1.5F;
        state.pitch = Mth.cos(ageInTicks * 0.06F) * 1.0F;

        boolean isThundering = entity.level().isThundering();
        boolean isRaining = entity.level().isRaining();
        float windSpeed = isThundering ? 0.22F : (isRaining ? 0.14F : 0.08F);
        float windAmplitude = isThundering ? 0.09F : (isRaining ? 0.06F : 0.04F);
        float windBase = isThundering ? -0.12F : -0.06F;
        state.windBow = windBase - Mth.sin(ageInTicks * windSpeed) * windAmplitude;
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

        boolean isCargo = entity instanceof CargoBoatEntity;
        boolean isTrade = !isCargo && ((entity instanceof TradeBoatEntity trade && !trade.isVoyageShip())
                || (entity instanceof SloopEntity sloop && sloop.isMerchantShip()));
        boolean hasCopperHull = (entity instanceof SloopEntity s && s.hasCopperHull());
        boolean hasBowLantern = (entity instanceof SloopEntity s && s.getBowLanternType() > 0);
        boolean hasBanner = (entity instanceof SloopEntity s && !s.getBannerStack().isEmpty())
                || (entity instanceof CargoBoatEntity c && !c.getBannerStack().isEmpty());
        boolean hasHarpoon = (entity instanceof SloopEntity s && s.hasSwivelHarpoon())
                || (entity instanceof TradeBoatEntity t && t.hasSwivelHarpoon());
        boolean hasTrawlNet = (entity instanceof SloopEntity s && s.hasTrawlNet())
                || (entity instanceof CargoBoatEntity c && c.hasTrawlNet());
        int figureheadType = (entity instanceof SloopEntity s) ? s.getFigureheadType() : 0;

        state.isCargo = isCargo;
        state.isTrade = isTrade;
        state.hasCopperHull = hasCopperHull;
        state.hasBowLantern = hasBowLantern;
        state.hasBanner = hasBanner;
        state.hasSwivelHarpoon = hasHarpoon;
        state.swivelHarpoonYRot = -0.08F + Mth.sin(ageInTicks * 0.06F) * 0.10F;
        state.hasTrawlNet = hasTrawlNet;
        state.trawlNetXRot = 1.12F + Mth.sin(ageInTicks * 0.12F) * 0.06F;
        state.figureheadType = figureheadType;

        int sailColorId = -1;
        int bowLanternType = 0;
        int pennantColorId = -1;
        ItemStack banner = ItemStack.EMPTY;

        if (entity instanceof SloopEntity sloop) {
            sailColorId = sloop.getSailColor();
            bowLanternType = sloop.getBowLanternType();
            banner = sloop.getBannerStack();
            if (banner.getItem() instanceof BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        } else if (entity instanceof CargoBoatEntity cargo && cargo.isPlayerControlled()) {
            sailColorId = cargo.getSailColor();
            banner = cargo.getBannerStack();
            if (banner.getItem() instanceof BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        }

        state.sailColorId = sailColorId;
        state.bowLantern = bowLanternType;
        state.pennantColorId = pennantColorId;
        state.bannerStack = banner;

        BlockPos mooredPos = getMooredPos(entity);
        if (mooredPos != null) {
            double ex = Mth.lerp(partialTicks, entity.xo, entity.getX());
            double ey = Mth.lerp(partialTicks, entity.yo, entity.getY());
            double ez = Mth.lerp(partialTicks, entity.zo, entity.getZ());

            float yawRad = state.yRot * Mth.DEG_TO_RAD;
            double sin = Mth.sin(yawRad);
            double cos = Mth.cos(yawRad);

            double bowX = -sin * 4.15D;
            double bowY = 1.18D;
            double bowZ =  cos * 4.15D;
            double sternX =  sin * 3.45D;
            double sternY = 1.30D;
            double sternZ = -cos * 3.45D;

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
        if (entity instanceof CargoBoatEntity c) return c.getMooredPos();
        return null;
    }

    @Override
    protected AABB getBoundingBoxForCulling(AbstractBoat entity) {
        AABB box = new AABB(
                entity.getX() - 10.0, entity.getY() - 3.0, entity.getZ() - 10.0,
                entity.getX() + 10.0, entity.getY() + 20.0, entity.getZ() + 10.0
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
        // Position boat realistically in the water with a proper keel draft
        poseStack.translate(0.0, 0.22, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));

        // Hurt / damage shake animation
        if (state.hurtTime > 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(Mth.sin(state.hurtTime) * state.hurtTime * state.damage / 25.0F * (float) state.hurtDir));
        }

        // Gentle natural water ocean sway
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.roll));
        poseStack.mulPose(Axis.XP.rotationDegrees(state.pitch));

        // Scale ship to grand sailing vessel proportions (2.4x scale)
        poseStack.scale(-2.4F, -2.4F, 2.4F);

        submitNodeCollector.submitCustomGeometry(poseStack, this.model.renderType(state.texture), (pose, buffer) -> {
            PoseStack renderPose = new PoseStack();
            renderPose.last().set(pose);
            this.model.setupAnim(state);
            this.model.renderCustomShip(state, renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY);
        });

        if (state.hasTrawlNet) {
            submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TRAWL_NET_TEXTURE), (pose, buffer) -> {
                PoseStack renderPose = new PoseStack();
                renderPose.last().set(pose);
                this.trawlNetBag.xRot = state.trawlNetXRot;
                this.trawlNetRoot.render(renderPose, buffer, state.lightCoords, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            });
        }

        // Render pure cloth Heraldic Banner on the back of the ship (stern crest & transom) with ZERO wooden pole/stick
        if (!state.bannerStack.isEmpty() && state.bannerStack.getItem() instanceof BannerItem bannerItem) {
            poseStack.pushPose();
            // Position flush against the stern crest & taffrail at the back of the ship (Z = 22.30 / 16, Y = -14.5 / 16)
            poseStack.translate(0.0F, -14.5F / 16.0F, 22.30F / 16.0F);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(0.38F, 0.38F, 0.38F);
            // Cancel STANDING_BANNER_FLAG's built-in -44.0F Y PartPose offset so top of cloth sits flush on stern crest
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
        // Never render floating nameplate above the ship
        return false;
    }

    public Identifier getTextureLocation(T entity) {
        if (entity instanceof CargoBoatEntity) {
            return CARGO_TEXTURE;
        }
        if (entity instanceof TradeBoatEntity trade) {
            if (trade.isVoyageShip()) {
                return SLOOP_TEXTURE;
            }
            return TRADE_TEXTURE;
        }
        if (entity instanceof SloopEntity sloop && sloop.isMerchantShip()) {
            return TRADE_TEXTURE;
        }
        return SLOOP_TEXTURE;
    }
}
