package com.lexovian.currentsoftrade.client.model;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;

/**
 * Sculpted Single-Masted Coastal Cutter Sloop Model (v1.1.0 — Curved Almond Hull + Billowing Sunlit Sails)
 *   - Plump, wide-bellied curved teardrop hull (L/W = 2.04) with outward-flared curved planking
 *   - Airy curved-ribbed wooden helm pergola awning over the raised aft captain's wheel
 *   - Single sturdy midship mast with octagonal Crow's Nest, 1 huge billowing square mainsail & sunlit triangular jib
 *   - Full customization: 16-color dyeable sails, curved hull-hugging copper armor, banners, lanterns, figureheads, harpoon & Corsair ram
 */
public class SloopModel extends EntityModel<Boat> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(CurrentsofTrade.MODID, "sloop"), "main");

    /** Plump, curved, flared teardrop hull cross-sections from bow (-21) to stern (+18.4). */
    public static final ShipMeshHelper.HullStation[] HULL_STATIONS = new ShipMeshHelper.HullStation[]{
            new ShipMeshHelper.HullStation(-21.0F, 2.0F, 0.5F, -0.4F, 0.9F, -4.5F, 1.2F,  -9.8F, -5.2F),
            new ShipMeshHelper.HullStation(-17.5F, 3.4F, 3.6F,  0.6F, 5.8F, -3.8F, 6.8F,  -9.2F, -4.8F),
            new ShipMeshHelper.HullStation(-12.0F, 3.8F, 5.8F,  0.8F, 8.4F, -3.5F, 9.4F,  -8.2F, -4.2F),
            new ShipMeshHelper.HullStation( -4.0F, 4.0F, 6.4F,  0.8F, 9.0F, -3.4F, 9.8F,  -7.6F, -4.0F),
            new ShipMeshHelper.HullStation(  2.0F, 3.8F, 6.0F,  0.8F, 8.6F, -3.6F, 9.4F,  -8.2F, -4.0F),
            new ShipMeshHelper.HullStation(  2.8F, 3.8F, 5.9F,  0.8F, 8.5F, -3.6F, 9.3F,  -9.2F, -6.8F),
            new ShipMeshHelper.HullStation( 11.0F, 3.5F, 4.8F,  0.6F, 7.4F, -4.0F, 8.0F,  -9.8F, -6.8F),
            new ShipMeshHelper.HullStation( 18.4F, 2.4F, 3.4F,  0.0F, 5.6F, -4.6F, 6.4F, -10.6F, -6.8F),
    };

    private final ModelPart helmWheel;
    private final ModelPart copperAnchors;
    private final ModelPart corsairRam;
    private final ModelPart pennantStaff;
    private final ModelPart lantern;
    private final ModelPart lanternBracket;
    private final ModelPart sternLantern;
    private final ModelPart swivelHarpoon;
    private final ModelPart figureheadJade;
    private final ModelPart figureheadIvory;
    private final ModelPart figureheadAmmonite;
    private final ModelPart root;

    private float windAnim = 0.0F;
    private float lastAgeInTicks = 0.0F;
    private boolean isCorsair = false;

    public SloopModel(ModelPart root) {
        this.root               = root;
        this.helmWheel          = root.getChild("helm_wheel");
        this.copperAnchors      = root.getChild("copper_anchors");
        this.corsairRam         = root.getChild("corsair_ram");
        this.pennantStaff       = root.getChild("pennant_staff");
        this.lantern            = root.getChild("lantern");
        this.lanternBracket     = root.getChild("lantern_bracket");
        this.sternLantern       = root.getChild("stern_lantern");
        this.swivelHarpoon      = root.getChild("swivel_harpoon");
        this.figureheadJade     = root.getChild("figurehead_jade");
        this.figureheadIvory    = root.getChild("figurehead_ivory");
        this.figureheadAmmonite = root.getChild("figurehead_ammonite");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // --- Short Punchy Cutter Bowsprit, Forestay & Curved Stempost ---
        // Bowsprit tip at (-12.5, -31.8)
        root.addOrReplaceChild("bowsprit",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.85F, -0.85F, -11.0F, 1.7F, 1.7F, 12.2F),
                PartPose.offsetAndRotation(0.0F, -9.8F, -21.2F, -0.25F, 0.0F, 0.0F));

        // Forestay from Crow's Nest (-45.5, -7.0) down to bowsprit tip (-12.4, -31.2): dy=33.1, dz=-24.2 -> len=41.0, rx=-0.631
        root.addOrReplaceChild("forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.32F, 0.0F, -0.32F, 0.64F, 41.0F, 0.64F),
                PartPose.offsetAndRotation(0.0F, -45.5F, -7.0F, -0.631F, 0.0F, 0.0F));

        root.addOrReplaceChild("stempost",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.9F, -11.2F, -22.8F, 1.8F, 11.2F, 1.8F),
                PartPose.ZERO);

        // --- Corsair Raider Iron Bow Ram ---
        root.addOrReplaceChild("corsair_ram",
                CubeListBuilder.create()
                        .texOffs(4, 436).addBox(-1.2F, -5.4F, -28.8F, 2.4F, 2.8F, 6.0F)
                        .texOffs(4, 436).addBox(-0.75F,-4.7F, -32.8F, 1.5F, 1.6F, 4.0F)
                        .texOffs(4, 436).addBox(-2.2F, -6.6F, -24.4F, 4.4F, 1.2F, 1.6F),
                PartPose.ZERO);

        // --- Bow Lantern hanging cleanly below bowsprit tip ---
        root.addOrReplaceChild("lantern",
                CubeListBuilder.create()
                        .texOffs(274, 434).addBox(-0.5F, -11.8F, -31.8F, 1.0F, 1.0F, 1.0F)
                        .texOffs(258, 434).addBox(-1.5F, -10.8F, -32.8F, 3.0F, 1.0F, 3.0F)
                        .texOffs(258, 440).addBox(-1.5F,  -9.8F, -32.8F, 3.0F, 3.0F, 3.0F)
                        .texOffs(258, 448).addBox(-1.5F,  -6.8F, -32.8F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- 1 Pair of Midship Cannons mounted on Wooden Carriages inside the Curved Plump Waist ---
        root.addOrReplaceChild("broadside_cannons",
                CubeListBuilder.create()
                        .texOffs(4, 436).addBox(-11.4F, -6.8F, -3.6F, 3.6F, 1.6F, 1.6F)
                        .texOffs(388, 436).addBox(-8.2F, -5.2F, -3.8F, 2.2F, 1.2F, 2.0F)
                        .texOffs(4, 436).addBox(  7.8F, -6.8F, -3.6F, 3.6F, 1.6F, 1.6F)
                        .texOffs(388, 436).addBox(  6.0F, -5.2F, -3.8F, 2.2F, 1.2F, 2.0F),
                PartPose.ZERO);

        // --- Single Sturdy Midship Mast (Z = -5.5), Crow's Nest, Yardarm & Shrouds ---
        root.addOrReplaceChild("mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.45F, -47.0F, -7.0F, 2.9F, 41.8F, 2.9F)
                        .texOffs(260, 116).addBox(-0.85F, -57.5F, -6.4F, 1.7F, 10.5F, 1.7F),
                PartPose.ZERO);

        root.addOrReplaceChild("mast_step",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-3.0F, -5.2F, -8.5F, 6.0F, 1.2F, 6.0F),
                PartPose.ZERO);

        // Signature Sloop Crow's Nest
        root.addOrReplaceChild("crows_nest",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-4.0F, -47.2F, -9.5F, 8.0F, 1.1F, 8.0F)
                        .addBox(-4.0F, -49.8F, -9.5F, 8.0F, 2.6F, 0.85F)
                        .addBox(-4.0F, -49.8F, -2.35F, 8.0F, 2.6F, 0.85F)
                        .addBox(-4.0F, -49.8F, -8.65F, 0.85F, 2.6F, 6.3F)
                        .addBox( 3.15F,-49.8F, -8.65F, 0.85F, 2.6F, 6.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("pennant_staff",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-0.45F, -62.0F, -6.0F, 0.9F, 4.5F, 0.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("yardarm",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-20.5F, -44.2F, -8.8F, 41.0F, 1.8F, 1.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -6.8F, 0.8F, 38.5F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -4.6F, 0.8F, 38.5F, 0.8F),
                PartPose.offsetAndRotation(-1.5F, -44.5F, 0.0F, 0.0F, 0.0F, 0.22F));

        root.addOrReplaceChild("shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -6.8F, 0.8F, 38.5F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -4.6F, 0.8F, 38.5F, 0.8F),
                PartPose.offsetAndRotation(1.5F, -44.5F, 0.0F, 0.0F, 0.0F, -0.22F));

        // --- Deck Props: Capstan, Barrels & Copper Anchors ---
        root.addOrReplaceChild("deck_props",
                CubeListBuilder.create()
                        .texOffs(388, 436).addBox(-1.5F, -6.2F, -13.2F, 3.0F, 2.2F, 3.0F)
                        .texOffs(260, 340).addBox(-5.6F, -7.2F, -11.4F, 2.6F, 3.0F, 2.6F)
                        .texOffs(4, 340).addBox(  3.2F, -6.8F, -11.2F, 2.6F, 2.6F, 2.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("copper_anchors",
                CubeListBuilder.create().texOffs(4, 436)
                        .addBox(-8.1F, -7.0F, -15.4F, 1.1F, 5.5F, 1.1F)
                        .addBox(-8.2F, -1.5F, -17.2F, 1.3F, 1.4F, 4.6F)
                        .addBox( 7.0F, -7.0F, -15.4F, 1.1F, 5.5F, 1.1F)
                        .addBox( 6.9F, -1.5F, -17.2F, 1.3F, 1.4F, 4.6F),
                PartPose.ZERO);

        // --- Airy Open-Slatted Curved Wooden Helm Canopy Pergola over Aft Wheel! ---
        root.addOrReplaceChild("cabin_bulkhead",
                CubeListBuilder.create().texOffs(260, 4)
                        .addBox(-7.4F, -6.8F, 2.2F, 14.8F, 2.8F, 0.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("quarterdeck_stairs",
                CubeListBuilder.create().texOffs(4, 116)
                        .addBox(-6.6F, -5.4F, 0.4F, 2.8F, 1.4F, 1.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("helm_canopy",
                CubeListBuilder.create()
                        // 4 slender timber corner posts following the tapered stern curve!
                        .texOffs(388, 436).addBox(-7.4F, -16.8F,  4.0F, 0.9F, 7.6F, 0.9F)
                        .texOffs(388, 436).addBox( 6.5F, -16.8F,  4.0F, 0.9F, 7.6F, 0.9F)
                        .texOffs(388, 436).addBox(-6.0F, -16.8F, 14.2F, 0.9F, 6.8F, 0.9F)
                        .texOffs(388, 436).addBox( 5.1F, -16.8F, 14.2F, 0.9F, 6.8F, 0.9F)
                        // Longitudinal eaves rails
                        .texOffs(388, 436).addBox(-7.0F, -17.4F,  3.6F, 1.0F, 0.8F, 11.8F)
                        .texOffs(388, 436).addBox( 6.0F, -17.4F,  3.6F, 1.0F, 0.8F, 11.8F)
                        // Airy open-slatted arched cross-ribs (light, nautical & unmistakable!)
                        .texOffs(4, 116).addBox(-7.2F, -18.1F,  4.0F, 14.4F, 0.7F, 1.6F)
                        .texOffs(4, 116).addBox(-6.9F, -18.3F,  7.0F, 13.8F, 0.7F, 1.6F)
                        .texOffs(4, 116).addBox(-6.5F, -18.3F, 10.0F, 13.0F, 0.7F, 1.6F)
                        .texOffs(4, 116).addBox(-6.1F, -18.1F, 13.0F, 12.2F, 0.7F, 1.6F),
                PartPose.ZERO);

        // --- Steering Wheel & Pedestal (compact for clear first-person forward visibility!) ---
        root.addOrReplaceChild("helm_stand",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-0.9F, -11.5F, 7.4F, 1.8F, 4.7F, 1.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("helm_wheel",
                CubeListBuilder.create()
                        .texOffs(388, 340).addBox(-0.8F, -0.8F, -0.45F, 1.6F, 1.6F, 0.90F)
                        .texOffs(388, 340).addBox(-0.45F, -3.0F, -0.35F, 0.9F, 2.2F, 0.70F)
                        .texOffs(388, 340).addBox(-0.45F,  0.8F, -0.35F, 0.9F, 2.2F, 0.70F)
                        .texOffs(388, 340).addBox(-3.0F, -0.45F, -0.35F, 2.2F, 0.9F, 0.70F)
                        .texOffs(388, 340).addBox( 0.8F, -0.45F, -0.35F, 2.2F, 0.9F, 0.70F)
                        .texOffs(388, 340).addBox(-1.7F, -2.4F, -0.25F, 3.4F, 0.7F, 0.50F)
                        .texOffs(388, 340).addBox(-1.7F,  1.7F, -0.25F, 3.4F, 0.7F, 0.50F)
                        .texOffs(388, 340).addBox(-2.4F, -1.7F, -0.25F, 0.7F, 3.4F, 0.50F)
                        .texOffs(388, 340).addBox( 1.7F, -1.7F, -0.25F, 0.7F, 3.4F, 0.50F),
                PartPose.offset(0.0F, -10.2F, 9.3F));

        // --- Stern Cabin Window, Rudder, Crest & Stern Lantern ---
        root.addOrReplaceChild("stern_windows",
                CubeListBuilder.create().texOffs(130, 462)
                        .addBox(-4.5F, -9.6F, 18.4F, 9.0F, 4.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_taffrail",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-6.6F, -11.8F, 17.4F, 13.2F, 1.2F, 1.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_crest",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-3.6F, -13.8F, 17.8F, 7.2F, 2.0F, 0.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("rudder_post",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.75F, -4.0F, 18.4F, 1.5F, 9.2F, 1.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("lantern_bracket",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-0.5F, -13.4F, 18.6F, 1.0F, 2.2F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_lantern",
                CubeListBuilder.create()
                        .texOffs(306, 434).addBox(-0.5F, -15.2F, 21.0F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox(-1.5F, -14.2F, 20.0F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox(-1.5F, -13.2F, 20.0F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox(-1.5F, -10.2F, 20.0F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- Optional Brass Swivel Harpoon ---
        root.addOrReplaceChild("swivel_harpoon",
                CubeListBuilder.create()
                        .texOffs(388, 436).addBox(-1.1F, -1.2F, -1.1F, 2.2F, 1.2F, 2.2F)
                        .texOffs(388, 340).addBox(-0.5F, -3.4F, -0.5F, 1.0F, 2.2F, 1.0F)
                        .texOffs(388, 340).addBox(-0.8F, -5.0F, -4.2F, 1.6F, 1.6F, 6.2F)
                        .texOffs(388, 436).addBox(-0.4F, -4.6F,  2.0F, 0.8F, 0.8F, 2.2F)
                        .texOffs(4, 436).addBox(-0.3F, -4.5F, -7.8F, 0.6F, 0.6F, 3.6F)
                        .texOffs(4, 436).addBox(-0.9F, -4.5F, -9.2F, 1.8F, 0.6F, 1.4F),
                PartPose.offset(4.4F, -9.2F, -18.5F));

        // --- Custom Ship Figureheads ---
        root.addOrReplaceChild("figurehead_jade",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.6F, -1.8F, -2.6F, 3.2F, 3.6F, 2.6F)
                        .texOffs(260, 228).addBox(-2.6F, -3.2F, -1.8F, 5.2F, 1.4F, 1.6F)
                        .texOffs(260, 228).addBox(-1.2F, -5.6F, -2.6F, 2.4F, 2.4F, 2.4F),
                PartPose.offset(0.0F, -7.6F, -22.8F));

        root.addOrReplaceChild("figurehead_ivory",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.4F, -1.4F, -2.4F, 2.8F, 2.8F, 2.4F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -6.8F, 2.0F, 2.0F, 4.4F)
                        .texOffs(260, 228).addBox(-0.65F, -0.65F, -11.2F, 1.3F, 1.3F, 4.4F),
                PartPose.offset(0.0F, -7.6F, -22.8F));

        root.addOrReplaceChild("figurehead_ammonite",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-2.2F, -2.2F, -2.4F, 4.4F, 4.4F, 2.4F)
                        .texOffs(260, 228).addBox(-1.4F, -3.2F, -3.4F, 2.8F, 6.4F, 1.0F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -4.4F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, -7.6F, -22.8F));

        return LayerDefinition.create(mesh, 512, 512);
    }

    @Override
    public void setupAnim(Boat entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.lastAgeInTicks = ageInTicks;
        boolean isThundering = entity.level().isThundering();
        boolean isRaining = entity.level().isRaining();
        float windSpeed = isThundering ? 0.22F : (isRaining ? 0.14F : 0.08F);
        float windAmp = isThundering ? 1.45F : (isRaining ? 1.15F : 0.85F);
        this.windAnim = Mth.sin(ageInTicks * windSpeed) * windAmp;

        float turnRate = entity.getYRot() - entity.yRotO;
        if (Math.abs(turnRate) > 0.05F) {
            this.helmWheel.zRot = -Mth.clamp(turnRate * 0.3F, -1.5F, 1.5F);
        } else if (entity.getDeltaMovement().lengthSqr() > 0.001) {
            this.helmWheel.zRot = Mth.sin(ageInTicks * 0.12F) * 0.15F;
        } else {
            this.helmWheel.zRot = 0.0F;
        }

        this.isCorsair = false;
        boolean hasCopper = false;
        boolean hasBowLantern = false;
        boolean hasBanner = false;
        boolean hasHarpoon = false;
        int figureheadType = 0;

        if (entity instanceof com.lexovian.currentsoftrade.entity.SloopEntity sloop) {
            this.isCorsair = sloop.isCorsairShip();
            hasCopper = sloop.hasCopperHull();
            hasBowLantern = sloop.getBowLanternType() > 0;
            hasBanner = !sloop.getBannerStack().isEmpty();
            hasHarpoon = sloop.hasSwivelHarpoon();
            figureheadType = sloop.getFigureheadType();
        } else if (entity instanceof com.lexovian.currentsoftrade.entity.TradeBoatEntity trade) {
            hasCopper = trade.hasCopperHull() || trade.isSyncedDrydockReinforced();
            hasBowLantern = trade.getBowLanternType() > 0 || trade.isWanderingTraderShip() || !trade.isPlayerControlled();
            hasBanner = !trade.getBannerStack().isEmpty();
            hasHarpoon = trade.hasSwivelHarpoon();
            figureheadType = trade.getFigureheadType();
        }

        this.corsairRam.visible         = this.isCorsair;
        this.copperAnchors.visible      = hasCopper;
        this.lantern.visible            = hasBowLantern;
        this.pennantStaff.visible       = !this.isCorsair;
        this.swivelHarpoon.visible      = hasHarpoon;
        if (hasHarpoon) {
            this.swivelHarpoon.yRot = -0.08F + Mth.sin(ageInTicks * 0.06F) * 0.10F;
        }
        this.figureheadJade.visible     = (figureheadType == 1);
        this.figureheadIvory.visible    = (figureheadType == 2);
        this.figureheadAmmonite.visible = (figureheadType == 3);

        this.lanternBracket.visible     = !hasBanner;
        this.sternLantern.visible       = !hasBanner;
    }

    public void renderCustomShip(Boat entity, PoseStack poseStack, VertexConsumer buffer,
                                 int packedLight, int packedOverlay) {
        int sailColorId = -1;
        int bowLantern = 0;
        int pennantColorId = -1;
        int figureheadType = 0;

        if (entity instanceof com.lexovian.currentsoftrade.entity.SloopEntity sloop) {
            sailColorId = sloop.getSailColor();
            bowLantern = sloop.getBowLanternType();
            figureheadType = sloop.getFigureheadType();
            if (sloop.getBannerStack().getItem() instanceof net.minecraft.world.item.BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        } else if (entity instanceof com.lexovian.currentsoftrade.entity.TradeBoatEntity trade) {
            sailColorId = trade.getSailColor();
            bowLantern = trade.getBowLanternType();
            figureheadType = trade.getFigureheadType();
            if (trade.getBannerStack().getItem() instanceof net.minecraft.world.item.BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        }

        int sailTint = (sailColorId >= 0) ? computeSailTintColor(sailColorId) : 0xFFFFFFFF;
        int pennantTint = (pennantColorId >= 0) ? computeSailTintColor(pennantColorId) : 0xFFFFFFFF;

        // 1. Sculpted, Plump Curved Teardrop Hull (watertight, flared planking, tapered deck!)
        ShipMeshHelper.renderLoftedHull(poseStack, buffer, packedLight, packedOverlay, HULL_STATIONS, 1.55F);

        // 2. Superstructure & Upgrades (Mast, Crow's Nest, Pergola Canopy, Wheel, Cannons, Lanterns, Figureheads)
        if (bowLantern > 0 || figureheadType > 0) {
            boolean prevL = this.lantern.visible;
            boolean prevSL = this.sternLantern.visible;
            boolean prevJ = this.figureheadJade.visible;
            boolean prevI = this.figureheadIvory.visible;
            boolean prevA = this.figureheadAmmonite.visible;

            if (bowLantern > 0) { this.lantern.visible = false; this.sternLantern.visible = false; }
            if (figureheadType > 0) {
                this.figureheadJade.visible = false;
                this.figureheadIvory.visible = false;
                this.figureheadAmmonite.visible = false;
            }
            this.root.render(poseStack, buffer, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            if (bowLantern > 0) {
                this.lantern.visible = prevL;
                this.sternLantern.visible = prevSL;
                int lc = (bowLantern == 2) ? 0xFF88EEFF : 0xFFFFFFFF;
                if (prevL) this.lantern.render(poseStack, buffer, 0xF000F0, packedOverlay, ((lc >> 16) & 0xFF) / 255.0F, ((lc >> 8) & 0xFF) / 255.0F, (lc & 0xFF) / 255.0F, ((lc >>> 24) & 0xFF) / 255.0F);
                if (prevSL) this.sternLantern.render(poseStack, buffer, 0xF000F0, packedOverlay, ((lc >> 16) & 0xFF) / 255.0F, ((lc >> 8) & 0xFF) / 255.0F, (lc & 0xFF) / 255.0F, ((lc >>> 24) & 0xFF) / 255.0F);
            }
            if (figureheadType > 0) {
                this.figureheadJade.visible = prevJ;
                this.figureheadIvory.visible = prevI;
                this.figureheadAmmonite.visible = prevA;
                if (prevJ) this.figureheadJade.render(poseStack, buffer, packedLight, packedOverlay, (((0xFF3FD99A) >> 16) & 0xFF) / 255.0F, (((0xFF3FD99A) >> 8) & 0xFF) / 255.0F, ((0xFF3FD99A) & 0xFF) / 255.0F, 1.0F);
                else if (prevI) this.figureheadIvory.render(poseStack, buffer, packedLight, packedOverlay, (((0xFFF8F4E3) >> 16) & 0xFF) / 255.0F, (((0xFFF8F4E3) >> 8) & 0xFF) / 255.0F, ((0xFFF8F4E3) & 0xFF) / 255.0F, 1.0F);
                else if (prevA) this.figureheadAmmonite.render(poseStack, buffer, packedLight, packedOverlay, (((0xFFE6B44C) >> 16) & 0xFF) / 255.0F, (((0xFFE6B44C) >> 8) & 0xFF) / 255.0F, ((0xFFE6B44C) & 0xFF) / 255.0F, 1.0F);
            }
        } else {
            this.root.render(poseStack, buffer, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        // 3. Single Bold Sunlit Billowing Square Mainsail (curls gracefully forward in the wind!)
        float belly = 4.4F + this.windAnim * 0.9F;
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -42.4F, -8.4F, 19.5F, 21.5F, belly,
                3.0F, 211.0F, 39.0F, 10.0F);

        // 4. Sunlit Curved Billowing Triangular Bow Jib (2.5px+ clear ahead of mainsail max billow -13.7!)
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -32.6F, -16.2F,
                0.0F, -13.2F, -30.4F,
                0.0F, -15.4F, -16.2F,
                1.9F + this.windAnim * 0.55F);

        // 5. Compact Waving Swallowtail Masthead Pennant
        if (!this.isCorsair) {
            ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                    0.0F, -61.2F, -5.5F, 11.5F, 2.6F, this.lastAgeInTicks);
        }
    }

    /** Backwards-compatible delegate used by TradeBoatModel & CargoBoatModel -> bright sunlit curved triangles! */
    public static void renderFlatTriangleSail(
            PoseStack poseStack, VertexConsumer buffer,
            int packedLight, int packedOverlay, int argbTint,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float swayC) {
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, argbTint,
                ax, ay, az, bx, by, bz, cx, cy, cz, 1.8F + swayC * 0.45F);
    }

    public static int computeSailTintColor(int colorId) {
        net.minecraft.world.item.DyeColor dye = net.minecraft.world.item.DyeColor.byId(colorId);
        float[] dc = dye.getTextureDiffuseColors();
        int r = (int) (dc[0] * 255.0F);
        int g = (int) (dc[1] * 255.0F);
        int b = (int) (dc[2] * 255.0F);
        r = Mth.clamp((int) (r * 0.88F + 255 * 0.12F), 0, 255);
        g = Mth.clamp((int) (g * 0.88F + 250 * 0.12F), 0, 255);
        b = Mth.clamp((int) (b * 0.88F + 240 * 0.12F), 0, 255);
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                                int packedLight, int packedOverlay, float r, float g, float b, float a) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
