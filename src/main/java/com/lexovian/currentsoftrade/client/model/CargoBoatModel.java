package com.lexovian.currentsoftrade.client.model;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.entity.CargoBoatEntity;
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
 * Sculpted Dutch Fluyt Heavy 3-Masted Cargo Freighter Model (v1.1.0 — Bulbous Tumblehome Belly + Billowing Sails)
 *   - Authentic pear-shaped Dutch Fluyt hull: blunt rounded bluff bow, massive 13.0px cargo belly curving sharply
 *     INWARD (tumblehome) to a narrow 9.6px working freighter deck, tapering to a narrow rounded poop cabin stern
 *   - Iconic Midship Cargo Derrick Crane with suspended hanging crate + Dynamic 3-Tier Cargo Hold Stacks
 *   - All-Square 3-Mast Workhorse Rig: 7 Sunlit Billowing Square Sails (Ochre & Forest-Green) + Clear Bow Jib
 */
public class CargoBoatModel extends EntityModel<Boat> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(CurrentsofTrade.MODID, "cargo_boat"), "main");

    /** Bulbous, pear-shaped Dutch Fluyt cargo hull cross-sections: massive 13.0px belly curving inward to 9.6px deck! */
    public static final ShipMeshHelper.HullStation[] HULL_STATIONS = new ShipMeshHelper.HullStation[]{
            new ShipMeshHelper.HullStation(-31.5F, 2.2F, 1.2F, -0.4F,  2.4F, -4.8F, 2.6F, -10.8F, -6.2F),
            new ShipMeshHelper.HullStation(-27.0F, 4.4F, 6.2F,  0.8F,  9.8F, -3.8F, 8.4F, -10.4F, -6.0F),
            new ShipMeshHelper.HullStation(-22.4F, 4.8F, 8.6F,  1.0F, 12.2F, -3.6F, 9.6F, -10.0F, -6.0F),
            new ShipMeshHelper.HullStation(-21.6F, 4.8F, 8.8F,  1.0F, 12.4F, -3.6F, 9.6F,  -9.6F, -4.0F),
            new ShipMeshHelper.HullStation( -9.0F, 5.2F, 9.6F,  1.2F, 13.0F, -3.4F, 9.8F,  -9.6F, -4.0F),
            new ShipMeshHelper.HullStation(  1.8F, 4.8F, 9.0F,  1.0F, 12.4F, -3.6F, 9.4F,  -9.8F, -4.0F),
            new ShipMeshHelper.HullStation(  2.6F, 4.8F, 8.8F,  1.0F, 12.2F, -3.6F, 9.2F, -11.4F, -6.5F),
            new ShipMeshHelper.HullStation( 14.0F, 4.4F, 7.2F,  0.8F, 10.6F, -4.0F, 8.2F, -11.8F, -6.5F),
            new ShipMeshHelper.HullStation( 24.8F, 2.6F, 4.6F,  0.0F,  7.8F, -4.8F, 6.4F, -12.6F, -6.5F),
    };

    private final ModelPart helmWheel;
    private final ModelPart cargoTier1;
    private final ModelPart cargoTier2;
    private final ModelPart cargoTier3;
    private final ModelPart cargoAnchors;
    private final ModelPart bowLantern;
    private final ModelPart lanternBracket;
    private final ModelPart sternLantern;
    private final ModelPart swivelHarpoon;
    private final ModelPart figureheadJade;
    private final ModelPart figureheadIvory;
    private final ModelPart figureheadAmmonite;
    private final ModelPart root;

    private float windAnim = 0.0F;
    private float lastAgeInTicks = 0.0F;

    public CargoBoatModel(ModelPart root) {
        this.root               = root;
        this.helmWheel          = root.getChild("helm_wheel");
        this.cargoTier1         = root.getChild("cargo_tier_1");
        this.cargoTier2         = root.getChild("cargo_tier_2");
        this.cargoTier3         = root.getChild("cargo_tier_3");
        this.cargoAnchors       = root.getChild("cargo_anchors");
        this.bowLantern         = root.getChild("bow_lantern");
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

        // --- Heavy Blunt Fluyt Bow, Sturdy Bowsprit, Forestay & Bow Lantern ---
        // Tip at (-14.2, -43.5)
        root.addOrReplaceChild("bowsprit",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.2F, -1.2F, -13.8F, 2.4F, 2.4F, 15.2F),
                PartPose.offsetAndRotation(0.0F, -10.8F, -30.5F, -0.24F, 0.0F, 0.0F));

        // Forestay: Foremast (-47.5, -24.0) -> Bowsprit tip (-14.0, -43.0): dy=33.5, dz=-19.0 -> len=38.5, rx=-0.516
        root.addOrReplaceChild("forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.34F, 0.0F, -0.34F, 0.68F, 38.5F, 0.68F),
                PartPose.offsetAndRotation(0.0F, -47.5F, -24.0F, -0.516F, 0.0F, 0.0F));

        root.addOrReplaceChild("stempost",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.3F, -12.0F, -33.0F, 2.6F, 12.0F, 1.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("bow_lantern",
                CubeListBuilder.create()
                        .texOffs(274, 434).addBox(-0.5F, -13.4F, -43.2F, 1.0F, 1.0F, 1.0F)
                        .texOffs(258, 434).addBox(-1.5F, -12.4F, -44.2F, 3.0F, 1.0F, 3.0F)
                        .texOffs(258, 440).addBox(-1.5F, -11.4F, -44.2F, 3.0F, 3.0F, 3.0F)
                        .texOffs(258, 448).addBox(-1.5F,  -8.4F, -44.2F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- Heavy Rope Fenders (seated flush into curved Fluyt belly + lanyards tied to gunwale!) ---
        root.addOrReplaceChild("cargo_fenders",
                CubeListBuilder.create().texOffs(388, 436)
                        // Port bumpers (inner face cleanly inside tumblehome planking, outer protruding ~0.6px)
                        .addBox(-13.4F, -5.2F, -13.0F, 2.0F, 3.4F, 2.2F)
                        .addBox(-13.2F, -5.2F,  -4.0F, 2.0F, 3.4F, 2.2F)
                        .addBox(-12.1F, -5.2F,   6.0F, 2.1F, 3.4F, 2.2F)
                        // Starboard bumpers
                        .addBox( 11.4F, -5.2F, -13.0F, 2.0F, 3.4F, 2.2F)
                        .addBox( 11.2F, -5.2F,  -4.0F, 2.0F, 3.4F, 2.2F)
                        .addBox( 10.0F, -5.2F,   6.0F, 2.1F, 3.4F, 2.2F),
                PartPose.ZERO);

        // Suspension ropes tying every bumper up along the tumblehome to the gunwale cap rail
        root.addOrReplaceChild("cargo_fender_ropes_port",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.4F, 0.0F, -12.3F, 0.8F, 5.4F, 0.8F)
                        .addBox(-0.4F, 0.0F,  -3.3F, 0.8F, 5.4F, 0.8F)
                        .addBox( 0.0F, -2.2F,  6.7F, 0.8F, 7.2F, 0.8F),
                PartPose.offsetAndRotation(-9.9F, -9.6F, 0.0F, 0.0F, 0.0F, 0.48F));

        root.addOrReplaceChild("cargo_fender_ropes_stbd",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.4F, 0.0F, -12.3F, 0.8F, 5.4F, 0.8F)
                        .addBox(-0.4F, 0.0F,  -3.3F, 0.8F, 5.4F, 0.8F)
                        .addBox(-0.8F, -2.2F,  6.7F, 0.8F, 7.2F, 0.8F),
                PartPose.offsetAndRotation(9.9F, -9.6F, 0.0F, 0.0F, 0.0F, -0.48F));

        root.addOrReplaceChild("cargo_coaming",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-5.8F, -5.2F, -19.2F, 11.6F, 1.2F, 1.0F)
                        .addBox(-5.8F, -5.2F,  -9.4F, 11.6F, 1.2F, 1.0F)
                        .addBox(-5.8F, -5.2F, -18.2F,  1.0F, 1.2F, 8.8F)
                        .addBox( 4.8F, -5.2F, -18.2F,  1.0F, 1.2F, 8.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("cargo_anchors",
                CubeListBuilder.create().texOffs(4, 436)
                        .addBox(-11.2F, -8.4F, -25.6F, 1.3F, 5.8F, 1.3F)
                        .addBox(-11.3F, -2.6F, -27.6F, 1.5F, 1.6F, 5.4F)
                        .addBox(-11.4F, -9.7F, -26.6F, 1.7F, 1.3F, 3.4F)
                        .addBox(  9.9F, -8.4F, -25.6F, 1.3F, 5.8F, 1.3F)
                        .addBox(  9.8F, -2.6F, -27.6F, 1.5F, 1.6F, 5.4F)
                        .addBox(  9.7F, -9.7F, -26.6F, 1.7F, 1.3F, 3.4F),
                PartPose.ZERO);

        // --- Iconic Heavy Cargo Derrick / Loading Boom Crane with Suspended Crate (strictly outside cargo_coaming X=5.8) ---
        root.addOrReplaceChild("cargo_crane",
                CubeListBuilder.create()
                        .texOffs(388, 436).addBox( 6.0F, -27.2F, -14.0F, 2.0F, 23.2F, 2.0F)
                        .texOffs(388, 436).addBox(-1.8F, -26.4F, -13.8F, 7.8F, 1.6F, 1.6F)
                        .texOffs(388, 228).addBox(-0.8F, -24.8F, -13.4F, 0.9F, 5.4F, 0.9F)
                        .texOffs(4, 436).addBox(-1.3F, -19.4F, -13.9F, 1.9F, 1.4F, 1.9F)
                        .texOffs(132, 340).addBox(-2.1F, -18.0F, -14.6F, 3.4F, 3.2F, 3.4F),
                PartPose.ZERO);

        // --- Dynamic 3-Tier Cargo Hold Stacks ---
        root.addOrReplaceChild("cargo_tier_1",
                CubeListBuilder.create()
                        .texOffs(4, 340).addBox(-4.6F, -9.2F, -18.0F, 4.4F, 5.2F, 4.4F)
                        .texOffs(132, 340).addBox( 0.2F, -9.0F, -17.8F, 4.4F, 5.0F, 4.4F)
                        .texOffs(260, 340).addBox(-4.6F, -8.4F, -13.2F, 3.0F, 4.4F, 3.0F)
                        .texOffs(260, 340).addBox(-1.2F, -8.4F, -13.2F, 3.0F, 4.4F, 3.0F)
                        .texOffs(4, 340).addBox(-5.2F, -8.2F,  -0.6F, 2.8F, 4.2F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("cargo_tier_2",
                CubeListBuilder.create()
                        .texOffs(132, 340).addBox(-4.4F, -13.6F, -17.8F, 4.0F, 4.4F, 4.0F)
                        .texOffs(4, 340).addBox( 0.4F, -13.2F, -17.6F, 3.8F, 4.2F, 3.8F)
                        .texOffs(260, 340).addBox( 2.0F,  -8.4F, -13.0F, 2.6F, 4.4F, 2.6F)
                        .texOffs(132, 340).addBox( 2.4F,  -8.4F,  -0.6F, 2.8F, 4.4F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("cargo_tier_3",
                CubeListBuilder.create()
                        .texOffs(4, 340).addBox(-2.8F, -17.8F, -17.4F, 5.0F, 4.2F, 3.8F)
                        .texOffs(260, 340).addBox(-4.4F, -12.6F, -13.0F, 2.8F, 4.2F, 2.8F)
                        .texOffs(132, 340).addBox(-1.2F, -12.6F, -13.0F, 2.8F, 4.2F, 2.8F),
                PartPose.ZERO);

        // =====================================================================
        // MAST 1: FOREMAST (Z = -23.0 — 2 Billowing Square Sails)
        // =====================================================================
        root.addOrReplaceChild("fore_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.3F, -48.0F, -24.3F, 2.6F, 40.8F, 2.6F)
                        .texOffs(260, 116).addBox(-0.9F, -59.5F, -23.9F, 1.8F, 11.5F, 1.8F)
                        .texOffs(388, 436).addBox(-2.8F,  -7.2F, -25.8F, 5.6F,  1.2F, 5.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_yard_1",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-16.0F, -39.1F, -25.9F, 32.0F, 1.6F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_yard_2",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-12.0F, -54.2F, -25.4F, 24.0F, 1.4F, 1.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -23.8F, 0.8F, 32.5F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -21.8F, 0.8F, 32.5F, 0.8F),
                PartPose.offsetAndRotation(-1.3F, -40.5F, 0.0F, 0.0F, 0.0F, 0.21F));

        root.addOrReplaceChild("fore_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -23.8F, 0.8F, 32.5F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -21.8F, 0.8F, 32.5F, 0.8F),
                PartPose.offsetAndRotation(1.3F, -40.5F, 0.0F, 0.0F, 0.0F, -0.21F));

        // =====================================================================
        // MAST 2: GRAND MAINMAST (Z = -4.5 — 3 Billowing Square Sails + Crow's Nest)
        // =====================================================================
        root.addOrReplaceChild("main_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.8F, -56.0F, -6.3F, 3.6F, 50.6F, 3.6F)
                        .texOffs(260, 116).addBox(-1.2F, -76.5F, -5.7F, 2.4F, 20.5F, 2.4F)
                        .texOffs(388, 436).addBox(-3.6F,  -5.4F, -8.1F, 7.2F,  1.4F, 7.2F)
                        .texOffs(388, 436).addBox(-0.5F, -82.0F, -5.0F, 1.0F,  5.5F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("crows_nest",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-4.4F, -46.5F, -8.9F, 8.8F, 1.2F, 8.8F)
                        .addBox(-4.4F, -49.2F, -8.9F, 8.8F, 2.7F, 0.9F)
                        .addBox(-4.4F, -49.2F, -1.0F, 8.8F, 2.7F, 0.9F)
                        .addBox(-4.4F, -49.2F, -8.0F, 0.9F, 2.7F, 7.0F)
                        .addBox( 3.5F, -49.2F, -8.0F, 0.9F, 2.7F, 7.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard_1",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-24.0F, -43.8F, -8.3F, 48.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard_2",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-19.0F, -59.6F, -7.4F, 38.0F, 1.6F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard_3",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-14.0F, -73.6F, -7.0F, 28.0F, 1.3F, 1.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -6.6F, 1.0F, 39.2F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -4.5F, 1.0F, 39.2F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -2.4F, 1.0F, 39.2F, 1.0F),
                PartPose.offsetAndRotation(-1.8F, -45.5F, 0.0F, 0.0F, 0.0F, 0.21F));

        root.addOrReplaceChild("main_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -6.6F, 1.0F, 39.2F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -4.5F, 1.0F, 39.2F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -2.4F, 1.0F, 39.2F, 1.0F),
                PartPose.offsetAndRotation(1.8F, -45.5F, 0.0F, 0.0F, 0.0F, -0.21F));

        // =====================================================================
        // MAST 3: MIZZENMAST (Z = +18.5 — 2 Billowing Square Sails)
        // =====================================================================
        root.addOrReplaceChild("mizzen_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.2F, -46.5F, 17.3F, 2.4F, 38.7F, 2.4F)
                        .texOffs(260, 116).addBox(-0.85F,-57.5F, 17.65F, 1.7F, 11.0F, 1.7F)
                        .texOffs(388, 436).addBox(-2.6F,  -7.8F, 15.9F, 5.2F,  1.3F, 5.2F),
                PartPose.ZERO);

        root.addOrReplaceChild("mizzen_yard_1",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-14.0F, -38.0F, 15.8F, 28.0F, 1.5F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("mizzen_yard_2",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-10.0F, -52.3F, 16.3F, 20.0F, 1.3F, 1.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("mizzen_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, 17.6F, 0.8F, 30.0F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, 19.4F, 0.8F, 30.0F, 0.8F),
                PartPose.offsetAndRotation(-1.2F, -39.5F, 0.0F, 0.0F, 0.0F, 0.21F));

        root.addOrReplaceChild("mizzen_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, 17.6F, 0.8F, 30.0F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, 19.4F, 0.8F, 30.0F, 0.8F),
                PartPose.offsetAndRotation(1.2F, -39.5F, 0.0F, 0.0F, 0.0F, -0.21F));

        // --- Interior Bulkheads, Cabin Portholes, Helm Wheel & Stern Gallery ---
        root.addOrReplaceChild("forecastle_bulkhead",
                CubeListBuilder.create().texOffs(260, 4)
                        .addBox(-7.6F, -6.0F, -22.2F, 15.2F, 2.0F, 0.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("cabin_bulkhead",
                CubeListBuilder.create()
                        .texOffs(260, 4).addBox(-7.4F, -6.5F, 2.0F, 14.8F, 2.5F, 0.8F)
                        .texOffs(160, 476).addBox(-5.2F, -6.0F, 1.0F, 3.0F, 2.0F, 1.0F)
                        .texOffs(160, 476).addBox( 2.2F, -6.0F, 1.0F, 3.0F, 2.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("quarterdeck_stairs",
                CubeListBuilder.create().texOffs(4, 116)
                        .addBox(-7.4F, -5.2F, 0.1F, 2.1F, 1.2F, 1.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("helm_stand",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-1.0F, -11.3F, 7.8F, 2.0F, 4.8F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("helm_wheel",
                CubeListBuilder.create()
                        .texOffs(388, 340).addBox(-0.8F, -0.8F, -0.45F, 1.6F, 1.6F, 0.90F)
                        .texOffs(388, 340).addBox(-0.45F, -3.1F, -0.35F, 0.9F, 2.3F, 0.70F)
                        .texOffs(388, 340).addBox(-0.45F,  0.8F, -0.35F, 0.9F, 2.3F, 0.70F)
                        .texOffs(388, 340).addBox(-3.1F, -0.45F, -0.35F, 2.3F, 0.9F, 0.70F)
                        .texOffs(388, 340).addBox( 0.8F, -0.45F, -0.35F, 2.3F, 0.9F, 0.70F)
                        .texOffs(388, 340).addBox(-1.8F, -2.5F, -0.25F, 3.6F, 0.7F, 0.50F)
                        .texOffs(388, 340).addBox(-1.8F,  1.8F, -0.25F, 3.6F, 0.7F, 0.50F)
                        .texOffs(388, 340).addBox(-2.5F, -1.8F, -0.25F, 0.7F, 3.6F, 0.50F)
                        .texOffs(388, 340).addBox( 1.8F, -1.8F, -0.25F, 0.7F, 3.6F, 0.50F),
                PartPose.offset(0.0F, -10.0F, 9.8F));

        root.addOrReplaceChild("stern_windows",
                CubeListBuilder.create().texOffs(130, 434)
                        .addBox(-5.8F, -11.4F, 24.8F, 11.6F, 4.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_taffrail",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-6.8F, -14.0F, 23.8F, 13.6F, 1.4F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_crest",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-4.4F, -16.2F, 24.1F, 8.8F, 2.2F, 0.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("rudder_post",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.0F, -4.5F, 24.8F, 2.0F, 10.5F, 2.2F),
                PartPose.ZERO);

        root.addOrReplaceChild("lantern_bracket",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-0.6F, -15.4F, 24.9F, 1.2F, 2.4F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_lantern",
                CubeListBuilder.create()
                        .texOffs(306, 434).addBox(-0.5F, -17.2F, 27.5F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox(-1.5F, -16.2F, 26.5F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox(-1.5F, -15.2F, 26.5F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox(-1.5F, -12.2F, 26.5F, 3.0F, 1.0F, 3.0F),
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
                PartPose.offset(6.4F, -10.5F, -26.4F));

        // --- Ship Figureheads (strictly beneath bowsprit!) ---
        root.addOrReplaceChild("figurehead_jade",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.6F, -1.8F, -2.6F, 3.2F, 3.6F, 2.6F)
                        .texOffs(260, 228).addBox(-2.6F, -3.2F, -1.8F, 5.2F, 1.4F, 1.6F)
                        .texOffs(260, 228).addBox(-1.2F, -5.6F, -2.6F, 2.4F, 2.4F, 2.4F),
                PartPose.offset(0.0F, -8.4F, -33.2F));

        root.addOrReplaceChild("figurehead_ivory",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.4F, -1.4F, -2.4F, 2.8F, 2.8F, 2.4F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -6.8F, 2.0F, 2.0F, 4.4F)
                        .texOffs(260, 228).addBox(-0.65F, -0.65F, -11.2F, 1.3F, 1.3F, 4.4F),
                PartPose.offset(0.0F, -8.4F, -33.2F));

        root.addOrReplaceChild("figurehead_ammonite",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-2.2F, -2.2F, -2.4F, 4.4F, 4.4F, 2.4F)
                        .texOffs(260, 228).addBox(-1.4F, -3.2F, -3.4F, 2.8F, 6.4F, 1.0F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -4.4F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, -8.4F, -33.2F));

        return LayerDefinition.create(mesh, 512, 512);
    }

    @Override
    public void setupAnim(Boat entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        this.lastAgeInTicks = ageInTicks;
        boolean isThundering = entity.level().isThundering();
        boolean isRaining = entity.level().isRaining();
        float windSpeed = isThundering ? 0.20F : (isRaining ? 0.13F : 0.075F);
        float windAmp = isThundering ? 1.40F : (isRaining ? 1.10F : 0.80F);
        this.windAnim = Mth.sin(ageInTicks * windSpeed) * windAmp;

        float turnRate = entity.getYRot() - entity.yRotO;
        if (Math.abs(turnRate) > 0.05F) {
            this.helmWheel.zRot = -Mth.clamp(turnRate * 0.3F, -1.5F, 1.5F);
        } else if (entity.getDeltaMovement().lengthSqr() > 0.001) {
            this.helmWheel.zRot = Mth.sin(ageInTicks * 0.12F) * 0.14F;
        } else {
            this.helmWheel.zRot = 0.0F;
        }

        boolean hasBanner = false;
        boolean hasHarpoon = false;
        boolean hasBowLantern = false;
        boolean hasCopper = false;
        int figureheadType = 0;
        int cargoStacks = 18;
        if (entity instanceof CargoBoatEntity cargo) {
            hasBanner = !cargo.getBannerStack().isEmpty();
            hasHarpoon = cargo.hasSwivelHarpoon();
            hasBowLantern = cargo.getBowLanternType() > 0 || !cargo.isPlayerControlled();
            hasCopper = cargo.hasCopperHull() || cargo.isSyncedDrydockReinforced() || !cargo.isPlayerControlled();
            figureheadType = cargo.getFigureheadType();
            cargoStacks = cargo.getSyncedCargoStacks();
            if (!cargo.isPlayerControlled() && cargoStacks == 0) {
                cargoStacks = 12;
            }
        }

        this.cargoTier1.visible         = cargoStacks >= 1;
        this.cargoTier2.visible         = cargoStacks >= 14;
        this.cargoTier3.visible         = cargoStacks >= 32;
        this.cargoAnchors.visible       = hasCopper;
        this.bowLantern.visible         = hasBowLantern;
        this.figureheadJade.visible     = (figureheadType == 1);
        this.figureheadIvory.visible    = (figureheadType == 2);
        this.figureheadAmmonite.visible = (figureheadType == 3);

        this.swivelHarpoon.visible = hasHarpoon;
        if (hasHarpoon) {
            this.swivelHarpoon.yRot = -0.08F + Mth.sin(ageInTicks * 0.06F) * 0.10F;
        }

        this.lanternBracket.visible = !hasBanner;
        this.sternLantern.visible   = !hasBanner;
    }

    public void renderCustomShip(Boat entity, PoseStack poseStack, VertexConsumer buffer,
                                 int packedLight, int packedOverlay) {
        int sailColorId = -1;
        int pennantColorId = -1;
        int bowLanternType = 0;
        int figureheadType = 0;
        if (entity instanceof CargoBoatEntity cargo) {
            sailColorId = cargo.getSailColor();
            bowLanternType = cargo.getBowLanternType();
            figureheadType = cargo.getFigureheadType();
            if (cargo.getBannerStack().getItem() instanceof net.minecraft.world.item.BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        }

        int sailTint = (sailColorId >= 0) ? SloopModel.computeSailTintColor(sailColorId) : 0xFFFFFFFF;
        int pennantTint = (pennantColorId >= 0) ? SloopModel.computeSailTintColor(pennantColorId) : 0xFFFFFFFF;

        // 1. Sculpted Bulbous Dutch Fluyt Pear-Shaped Freighter Hull!
        ShipMeshHelper.renderLoftedHull(poseStack, buffer, packedLight, packedOverlay, HULL_STATIONS, 1.65F);

        // 2. Superstructure, Derrick Crane, Cargo Stacks & Upgrades
        if (bowLanternType > 0 || figureheadType > 0) {
            boolean prevBL = this.bowLantern.visible;
            boolean prevSL = this.sternLantern.visible;
            boolean prevJ = this.figureheadJade.visible;
            boolean prevI = this.figureheadIvory.visible;
            boolean prevA = this.figureheadAmmonite.visible;

            if (bowLanternType > 0) { this.bowLantern.visible = false; this.sternLantern.visible = false; }
            if (figureheadType > 0) {
                this.figureheadJade.visible = false;
                this.figureheadIvory.visible = false;
                this.figureheadAmmonite.visible = false;
            }
            this.root.render(poseStack, buffer, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            if (bowLanternType > 0) {
                this.bowLantern.visible = prevBL;
                this.sternLantern.visible = prevSL;
                int lc = (bowLanternType == 2) ? 0xFF88EEFF : 0xFFFFFFFF;
                if (prevBL) this.bowLantern.render(poseStack, buffer, 0xF000F0, packedOverlay, ((lc >> 16) & 0xFF) / 255.0F, ((lc >> 8) & 0xFF) / 255.0F, (lc & 0xFF) / 255.0F, ((lc >>> 24) & 0xFF) / 255.0F);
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

        float sqBelly = 4.0F + this.windAnim * 0.80F;

        // 3. Foremast: 2 Sunlit Billowing Square Sails (Ochre & Forest-Green)
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -37.5F, -25.4F, 15.0F, 16.0F, sqBelly * 0.85F,
                3.0F, 269.0F, 30.0F, 8.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -52.8F, -24.9F, 11.0F, 11.0F, sqBelly * 0.72F,
                3.0F, 283.0F, 22.0F, 11.0F);

        // 4. Grand Mainmast: 3 Wide Sunlit Billowing Square Sails
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -41.8F, -7.8F, 23.0F, 20.0F, sqBelly * 1.05F,
                3.0F, 211.0F, 46.0F, 10.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -58.0F, -7.1F, 18.0F, 12.0F, sqBelly * 0.88F,
                3.0F, 239.0F, 36.0F, 12.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -72.3F, -6.6F, 13.0F, 10.0F, sqBelly * 0.74F,
                3.0F, 255.0F, 26.0F, 10.0F);

        // 5. Mizzenmast: 2 Compact Sunlit Billowing Square Sails
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -36.5F, 16.2F, 13.0F, 14.0F, sqBelly * 0.78F,
                3.0F, 299.0F, 26.0F, 7.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -51.0F, 16.5F,  9.0F, 11.0F, sqBelly * 0.65F,
                3.0F, 311.0F, 18.0F, 11.0F);

        // 6. Sunlit Billowing Freighter Bow Jib (strictly 2.4px+ clear ahead of Fore Course max billow -29.6!)
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -33.2F, -32.0F,
                0.0F, -15.6F, -42.0F,
                0.0F, -17.2F, -32.0F,
                2.0F + this.windAnim * 0.55F);

        // 7. Compact Waving Hanseatic Freighter Pennant
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -81.2F, -4.5F, 13.0F, 2.8F, this.lastAgeInTicks);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                                int packedLight, int packedOverlay, float r, float g, float b, float a) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
