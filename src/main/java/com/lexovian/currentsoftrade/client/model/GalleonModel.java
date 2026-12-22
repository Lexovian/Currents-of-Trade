package com.lexovian.currentsoftrade.client.model;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.entity.SloopEntity;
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
 * Colossal Sculpted Baroque 18th-Century Royal Flagship Galleon Model (v1.1.0)
 *   - Wide tumblehome curved hull (12.6px waterline belly curving INWARD to 10.8px gunwale!) + dramatic 3-deck crescent sheer
 *   - High curving beakhead bow, steeply upturned bowsprit with Spritsail Jackstaff & under-slung Spritsail
 *   - Towering 3-tier overhanging Baroque Stern Castle with double gallery windows, gilded balcony & 3 Admiral Lanterns
 *   - Full Ship-of-the-Line Billowing Sunlit Sail Plan: Spritsail + Twin Jibs + 3 Masts (6 Square Sails + 2 Staysails + Gaff Spanker)
 */
public class GalleonModel extends EntityModel<Boat> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(CurrentsofTrade.MODID, "galleon"), "main");

    /** Wide tumblehome curved Baroque Galleon hull cross-sections with dramatic 3-deck crescent sheer. */
    public static final ShipMeshHelper.HullStation[] HULL_STATIONS = new ShipMeshHelper.HullStation[]{
            new ShipMeshHelper.HullStation(-34.0F, 1.8F, 0.6F, -1.0F,  1.2F, -6.2F,  1.8F, -13.2F,  -8.0F),
            new ShipMeshHelper.HullStation(-28.0F, 4.2F, 4.6F,  0.6F,  8.0F, -4.6F,  7.4F, -12.4F,  -7.6F),
            new ShipMeshHelper.HullStation(-22.5F, 4.8F, 7.2F,  0.8F, 11.4F, -4.0F, 10.2F, -11.6F,  -7.2F),
            new ShipMeshHelper.HullStation(-21.7F, 4.8F, 7.4F,  0.8F, 11.6F, -4.0F, 10.4F, -10.6F,  -4.0F),
            new ShipMeshHelper.HullStation( -8.0F, 5.0F, 8.4F,  1.0F, 12.6F, -3.8F, 10.8F, -10.2F,  -4.0F),
            new ShipMeshHelper.HullStation(  2.0F, 4.8F, 8.0F,  1.0F, 12.2F, -4.0F, 10.4F, -10.6F,  -4.0F),
            new ShipMeshHelper.HullStation(  2.8F, 4.8F, 7.8F,  1.0F, 12.0F, -4.2F, 10.2F, -13.4F,  -6.8F),
            new ShipMeshHelper.HullStation( 13.5F, 4.4F, 6.8F,  0.6F, 10.8F, -4.8F,  9.2F, -14.6F,  -6.8F),
            new ShipMeshHelper.HullStation( 14.3F, 4.4F, 6.6F,  0.6F, 10.6F, -5.0F,  9.0F, -17.8F, -11.2F),
            new ShipMeshHelper.HullStation( 26.4F, 2.6F, 4.4F, -0.4F,  8.4F, -6.2F,  7.2F, -20.4F, -11.2F),
    };

    private final ModelPart spankerRig;
    private final ModelPart helmWheel;
    private final ModelPart copperAnchors;
    private final ModelPart lantern;
    private final ModelPart sternLanterns;
    private final ModelPart swivelHarpoonStbd;
    private final ModelPart swivelHarpoonPort;
    private final ModelPart figureheadJade;
    private final ModelPart figureheadIvory;
    private final ModelPart figureheadAmmonite;
    private final ModelPart root;

    private float windAnim = 0.0F;
    private float lastAgeInTicks = 0.0F;

    public GalleonModel(ModelPart root) {
        this.root               = root;
        this.spankerRig         = root.getChild("spanker_rig");
        this.helmWheel          = root.getChild("helm_wheel");
        this.copperAnchors      = root.getChild("copper_anchors");
        this.lantern            = root.getChild("lantern");
        this.sternLanterns      = root.getChild("stern_lanterns");
        this.swivelHarpoonStbd  = root.getChild("swivel_harpoon_stbd");
        this.swivelHarpoonPort  = root.getChild("swivel_harpoon_port");
        this.figureheadJade     = root.getChild("figurehead_jade");
        this.figureheadIvory    = root.getChild("figurehead_ivory");
        this.figureheadAmmonite = root.getChild("figurehead_ammonite");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // --- Grand Curved Beakhead Bow, Steep Bowsprit (-0.38 rad), Jackstaff & Spritsail Yard ---
        root.addOrReplaceChild("bowsprit",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.2F, -1.2F, -19.5F, 2.4F, 2.4F, 21.0F),
                PartPose.offsetAndRotation(0.0F, -12.6F, -32.2F, -0.38F, 0.0F, 0.0F));

        // Miniature horizontal Spritsail Yard slung under the bowsprit (iconic 18th-century Galleon detail!)
        root.addOrReplaceChild("spritsail_yard",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-10.0F, -15.4F, -44.2F, 20.0F, 1.2F, 1.2F),
                PartPose.ZERO);

        root.addOrReplaceChild("bow_jackstaff",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-0.55F, -30.5F, -50.2F, 1.1F, 10.8F, 1.1F)
                        .texOffs(388, 340).addBox(-1.4F,  -20.8F, -50.8F, 2.8F,  1.2F, 2.2F),
                PartPose.ZERO);

        root.addOrReplaceChild("forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.38F, 0.0F, -0.38F, 0.76F, 36.8F, 0.76F),
                PartPose.offsetAndRotation(0.0F, -47.0F, -23.0F, -0.610F, 0.0F, 0.0F));

        root.addOrReplaceChild("outer_forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.34F, 0.0F, -0.34F, 0.68F, 50.6F, 0.68F),
                PartPose.offsetAndRotation(0.0F, -62.0F, -22.5F, -0.555F, 0.0F, 0.0F));

        root.addOrReplaceChild("stempost",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.2F, -14.2F, -35.2F, 2.4F, 14.2F, 1.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("beakhead_knee",
                CubeListBuilder.create()
                        .texOffs(388, 340).addBox(-1.0F, -11.0F, -38.2F, 2.0F, 4.4F, 3.0F)
                        .texOffs(388, 340).addBox(-0.85F,-12.8F, -40.6F, 1.7F, 2.6F, 2.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("lantern",
                CubeListBuilder.create()
                        .texOffs(274, 434).addBox(-0.5F, -19.2F, -49.8F, 1.0F, 1.0F, 1.0F)
                        .texOffs(258, 434).addBox(-1.5F, -18.2F, -50.8F, 3.0F, 1.0F, 3.0F)
                        .texOffs(258, 440).addBox(-1.5F, -17.2F, -50.8F, 3.0F, 3.0F, 3.0F)
                        .texOffs(258, 448).addBox(-1.5F, -14.2F, -50.8F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- 8 Heavy Broadside Cannons seated solidly through the Wide Tumblehome Belly + Brass Gunport Lids ---
        root.addOrReplaceChild("broadside_cannons",
                CubeListBuilder.create()
                        .texOffs(4, 436).addBox(-13.4F, -7.2F, -18.8F, 2.8F, 1.8F, 1.8F)
                        .texOffs(4, 436).addBox(-13.8F, -7.0F, -11.8F, 2.8F, 1.8F, 1.8F)
                        .texOffs(4, 436).addBox(-13.8F, -7.0F,  -4.8F, 2.8F, 1.8F, 1.8F)
                        .texOffs(4, 436).addBox(-13.4F, -7.2F,   2.2F, 2.8F, 1.8F, 1.8F)
                        .texOffs(388, 340).addBox(-12.8F, -8.3F, -19.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(388, 340).addBox(-13.2F, -8.1F, -12.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(388, 340).addBox(-13.2F, -8.1F,  -5.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(388, 340).addBox(-12.8F, -8.3F,   2.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(4, 436).addBox( 10.6F, -7.2F, -18.8F, 2.8F, 1.8F, 1.8F)
                        .texOffs(4, 436).addBox( 11.0F, -7.0F, -11.8F, 2.8F, 1.8F, 1.8F)
                        .texOffs(4, 436).addBox( 11.0F, -7.0F,  -4.8F, 2.8F, 1.8F, 1.8F)
                        .texOffs(4, 436).addBox( 10.6F, -7.2F,   2.2F, 2.8F, 1.8F, 1.8F)
                        .texOffs(388, 340).addBox( 11.2F, -8.3F, -19.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(388, 340).addBox( 11.6F, -8.1F, -12.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(388, 340).addBox( 11.6F, -8.1F,  -5.0F, 1.6F, 0.9F, 2.2F)
                        .texOffs(388, 340).addBox( 11.2F, -8.3F,   2.0F, 1.6F, 0.9F, 2.2F),
                PartPose.ZERO);

        root.addOrReplaceChild("crew_benches",
                CubeListBuilder.create().texOffs(4, 116)
                        .addBox(-8.2F, -5.4F, -12.0F, 3.0F, 1.4F, 4.0F)
                        .addBox( 5.2F, -5.4F, -12.0F, 3.0F, 1.4F, 4.0F)
                        .addBox(-8.2F, -5.4F,  -2.2F, 3.0F, 1.4F, 2.8F)
                        .addBox( 5.2F, -5.4F,  -2.2F, 3.0F, 1.4F, 2.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("copper_anchors",
                CubeListBuilder.create().texOffs(4, 436)
                        .addBox(-10.8F, -9.0F, -25.8F, 1.3F, 6.2F, 1.3F)
                        .addBox(-10.9F, -2.8F, -27.8F, 1.5F, 1.6F, 5.4F)
                        .addBox(  9.5F, -9.0F, -25.8F, 1.3F, 6.2F, 1.3F)
                        .addBox(  9.4F, -2.8F, -27.8F, 1.5F, 1.6F, 5.4F),
                PartPose.ZERO);

        // =====================================================================
        // MAST 1: FOREMAST (Z = -21.5)
        // =====================================================================
        root.addOrReplaceChild("fore_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.5F, -48.5F, -23.0F, 3.0F, 40.3F, 3.0F)
                        .texOffs(260, 116).addBox(-1.0F, -64.0F, -22.5F, 2.0F, 15.5F, 2.0F)
                        .texOffs(388, 436).addBox(-3.2F,  -8.2F, -24.7F, 6.4F,  1.0F, 6.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_top",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-4.0F, -46.8F, -25.5F, 8.0F, 1.1F, 8.0F)
                        .addBox(-4.0F, -49.0F, -25.5F, 8.0F, 2.2F, 0.85F)
                        .addBox(-4.0F, -49.0F, -18.35F, 8.0F, 2.2F, 0.85F)
                        .addBox(-4.0F, -49.0F, -24.65F, 0.85F, 2.2F, 6.3F)
                        .addBox( 3.15F,-49.0F, -24.65F, 0.85F, 2.2F, 6.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_yard_1",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-18.5F, -43.0F, -24.6F, 37.0F, 1.7F, 1.7F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_yard_2",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-13.5F, -59.0F, -24.1F, 27.0F, 1.4F, 1.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -22.5F, 0.9F, 36.0F, 0.9F)
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -20.5F, 0.9F, 36.0F, 0.9F),
                PartPose.offsetAndRotation(-1.5F, -44.0F, 0.0F, 0.0F, 0.0F, 0.22F));

        root.addOrReplaceChild("fore_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -22.5F, 0.9F, 36.0F, 0.9F)
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -20.5F, 0.9F, 36.0F, 0.9F),
                PartPose.offsetAndRotation(1.5F, -44.0F, 0.0F, 0.0F, 0.0F, -0.22F));

        // --- Inter-Mast Stays ---
        root.addOrReplaceChild("inter_stay_fore",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.34F, 0.0F, -0.34F, 0.68F, 34.2F, 0.68F),
                PartPose.offsetAndRotation(0.0F, -47.0F, -4.5F, -0.470F, 0.0F, 0.0F));

        root.addOrReplaceChild("inter_stay_aft",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.30F, 0.0F, -0.30F, 0.60F, 32.6F, 0.60F),
                PartPose.offsetAndRotation(0.0F, -48.0F, 18.2F, -0.648F, 0.0F, 0.0F));

        // =====================================================================
        // MAST 2: TOWERING ROYAL MAINMAST (Z = -3.0)
        // =====================================================================
        root.addOrReplaceChild("main_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.9F, -58.0F, -4.9F, 3.8F, 52.6F, 3.8F)
                        .texOffs(260, 116).addBox(-1.2F, -80.5F, -4.2F, 2.4F, 22.5F, 2.4F)
                        .texOffs(388, 436).addBox(-4.0F,  -5.4F, -7.0F, 8.0F,  1.4F, 8.0F)
                        .texOffs(388, 340).addBox(-0.5F, -86.5F, -3.5F, 1.0F,  6.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("crows_nest",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-4.6F, -48.5F, -7.6F, 9.2F, 1.2F, 9.2F)
                        .addBox(-4.6F, -51.4F, -7.6F, 9.2F, 2.9F, 0.9F)
                        .addBox(-4.6F, -51.4F,  0.7F, 9.2F, 2.9F, 0.9F)
                        .addBox(-4.6F, -51.4F, -6.7F, 0.9F, 2.9F, 7.4F)
                        .addBox( 3.7F, -51.4F, -6.7F, 0.9F, 2.9F, 7.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard_1",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-25.0F, -45.5F, -7.1F, 50.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard_2",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-20.0F, -62.0F, -6.3F, 40.0F, 1.6F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard_3",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-15.0F, -76.5F, -5.7F, 30.0F, 1.4F, 1.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -5.3F, 1.0F, 41.0F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -3.0F, 1.0F, 41.0F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -0.7F, 1.0F, 41.0F, 1.0F),
                PartPose.offsetAndRotation(-1.9F, -47.5F, 0.0F, 0.0F, 0.0F, 0.22F));

        root.addOrReplaceChild("main_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -5.3F, 1.0F, 41.0F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -3.0F, 1.0F, 41.0F, 1.0F)
                        .texOffs(388, 228).addBox(-0.5F, 0.0F, -0.7F, 1.0F, 41.0F, 1.0F),
                PartPose.offsetAndRotation(1.9F, -47.5F, 0.0F, 0.0F, 0.0F, -0.22F));

        // =====================================================================
        // MAST 3: ROYAL MIZZENMAST (Z = +19.0, perched atop high Poop Deck!)
        // =====================================================================
        root.addOrReplaceChild("mizzen_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.3F, -50.0F, 17.7F, 2.6F, 37.8F, 2.6F)
                        .texOffs(260, 116).addBox(-0.85F,-62.0F, 18.15F, 1.7F, 12.0F, 1.7F)
                        .texOffs(388, 436).addBox(-2.5F, -12.4F, 16.5F, 5.0F,  1.2F, 5.0F)
                        .texOffs(388, 340).addBox(-0.4F, -67.0F, 18.6F, 0.8F,  5.0F, 0.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("mizzen_yard_top",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-11.0F, -58.8F, 16.6F, 22.0F, 1.3F, 1.3F),
                PartPose.ZERO);

        PartDefinition spankerDef = root.addOrReplaceChild("spanker_rig",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-0.75F, 19.5F, 1.2F, 1.5F, 1.5F, 18.5F),
                PartPose.offset(0.0F, -45.5F, 19.0F));
        spankerDef.addOrReplaceChild("spanker_gaff",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.65F, -0.65F, 1.2F, 1.3F, 1.3F, 16.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.44F, 0.0F, 0.0F));

        // --- Interior Deck Step Bulkheads (with Glowing Cabin Windows!) & Steering Wheel ---
        root.addOrReplaceChild("forecastle_bulkhead",
                CubeListBuilder.create().texOffs(260, 4)
                        .addBox(-8.6F, -7.2F, -22.2F, 17.2F, 3.2F, 0.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("cabin_bulkhead",
                CubeListBuilder.create()
                        .texOffs(260, 4).addBox(-8.6F, -6.8F, 2.2F, 17.2F, 2.8F, 0.8F)
                        .texOffs(160, 476).addBox(-5.6F, -6.2F, 1.2F, 3.0F, 2.0F, 1.0F)
                        .texOffs(160, 476).addBox( 2.6F, -6.2F, 1.2F, 3.0F, 2.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("poop_bulkhead",
                CubeListBuilder.create()
                        .texOffs(260, 4).addBox(-7.4F, -11.2F, 13.8F, 14.8F, 4.4F, 0.8F)
                        .texOffs(160, 476).addBox(-5.2F, -10.4F, 12.8F, 3.0F, 2.0F, 1.0F)
                        .texOffs(160, 476).addBox( 2.2F, -10.4F, 12.8F, 3.0F, 2.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("helm_stand",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-1.0F, -11.6F, 7.6F, 2.0F, 4.8F, 1.5F),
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
                PartPose.offset(0.0F, -10.2F, 9.6F));

        // --- Towering Baroque Royal Stern Gallery, Double Windows, Gilded Balcony & 3 Admiral Lanterns ---
        root.addOrReplaceChild("stern_windows_lower",
                CubeListBuilder.create().texOffs(130, 434)
                        .addBox(-6.0F, -11.8F, 26.4F, 12.0F, 4.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_windows_upper",
                CubeListBuilder.create().texOffs(130, 448)
                        .addBox(-5.0F, -18.8F, 26.4F, 10.0F, 4.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_balcony",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-6.8F, -13.6F, 26.4F, 13.6F, 1.0F, 2.4F)
                        .addBox(-6.8F, -15.6F, 28.0F,  0.8F, 2.0F, 0.8F)
                        .addBox(-2.4F, -15.6F, 28.0F,  0.8F, 2.0F, 0.8F)
                        .addBox( 1.6F, -15.6F, 28.0F,  0.8F, 2.0F, 0.8F)
                        .addBox( 6.0F, -15.6F, 28.0F,  0.8F, 2.0F, 0.8F)
                        .addBox(-7.0F, -16.3F, 27.9F, 14.0F, 0.7F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_taffrail",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-7.4F, -21.8F, 25.4F, 14.8F, 1.4F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_crest",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-4.6F, -24.0F, 25.7F, 9.2F, 2.2F, 0.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("rudder_post",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.1F, -4.5F, 26.4F, 2.2F, 10.5F, 2.2F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_lanterns",
                CubeListBuilder.create()
                        // Center Admiral Lantern
                        .texOffs(306, 434).addBox(-0.5F, -27.4F, 27.8F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox(-1.5F, -26.4F, 26.8F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox(-1.5F, -25.4F, 26.8F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox(-1.5F, -22.4F, 26.8F, 3.0F, 1.0F, 3.0F)
                        // Port Royal Lantern
                        .texOffs(306, 434).addBox(-6.3F, -25.6F, 27.4F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox(-7.3F, -24.6F, 26.4F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox(-7.3F, -23.6F, 26.4F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox(-7.3F, -20.6F, 26.4F, 3.0F, 1.0F, 3.0F)
                        // Starboard Royal Lantern
                        .texOffs(306, 434).addBox( 5.3F, -25.6F, 27.4F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox( 4.3F, -24.6F, 26.4F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox( 4.3F, -23.6F, 26.4F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox( 4.3F, -20.6F, 26.4F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- Twin Heavy Brass Swivel Harpoons ---
        CubeListBuilder harpoonGeom = CubeListBuilder.create()
                .texOffs(388, 436).addBox(-1.1F, -1.2F, -1.1F, 2.2F, 1.2F, 2.2F)
                .texOffs(388, 340).addBox(-0.5F, -3.4F, -0.5F, 1.0F, 2.2F, 1.0F)
                .texOffs(388, 340).addBox(-0.8F, -5.0F, -4.2F, 1.6F, 1.6F, 6.2F)
                .texOffs(388, 436).addBox(-0.4F, -4.6F,  2.0F, 0.8F, 0.8F, 2.2F)
                .texOffs(4, 436).addBox(-0.3F, -4.5F, -7.8F, 0.6F, 0.6F, 3.6F)
                .texOffs(4, 436).addBox(-0.9F, -4.5F, -9.2F, 1.8F, 0.6F, 1.4F);
        root.addOrReplaceChild("swivel_harpoon_stbd", harpoonGeom, PartPose.offset( 6.0F, -12.4F, -27.5F));
        root.addOrReplaceChild("swivel_harpoon_port", harpoonGeom, PartPose.offset(-6.0F, -12.4F, -27.5F));

        // --- Ship Figureheads ---
        root.addOrReplaceChild("figurehead_jade",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.6F, -1.8F, -2.6F, 3.2F, 3.6F, 2.6F)
                        .texOffs(260, 228).addBox(-2.6F, -3.2F, -1.8F, 5.2F, 1.4F, 1.6F)
                        .texOffs(260, 228).addBox(-1.2F, -5.6F, -2.6F, 2.4F, 2.4F, 2.4F),
                PartPose.offset(0.0F, -10.6F, -40.8F));

        root.addOrReplaceChild("figurehead_ivory",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.4F, -1.4F, -2.4F, 2.8F, 2.8F, 2.4F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -6.8F, 2.0F, 2.0F, 4.4F)
                        .texOffs(260, 228).addBox(-0.65F, -0.65F, -11.2F, 1.3F, 1.3F, 4.4F),
                PartPose.offset(0.0F, -10.6F, -40.8F));

        root.addOrReplaceChild("figurehead_ammonite",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-2.2F, -2.2F, -2.4F, 4.4F, 4.4F, 2.4F)
                        .texOffs(260, 228).addBox(-1.4F, -3.2F, -3.4F, 2.8F, 6.4F, 1.0F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -4.4F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, -10.6F, -40.8F));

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

        this.spankerRig.yRot = 0.15F + Mth.sin(ageInTicks * (windSpeed * 1.2F)) * 0.055F;

        float turnRate = entity.getYRot() - entity.yRotO;
        if (Math.abs(turnRate) > 0.05F) {
            this.helmWheel.zRot = -Mth.clamp(turnRate * 0.3F, -1.5F, 1.5F);
        } else if (entity.getDeltaMovement().lengthSqr() > 0.001) {
            this.helmWheel.zRot = Mth.sin(ageInTicks * 0.12F) * 0.14F;
        } else {
            this.helmWheel.zRot = 0.0F;
        }

        boolean hasCopper = (entity instanceof SloopEntity s && s.hasCopperHull());
        boolean hasBowLantern = (entity instanceof SloopEntity s && s.getBowLanternType() > 0);
        boolean hasBanner = (entity instanceof SloopEntity s && !s.getBannerStack().isEmpty());
        boolean hasHarpoon = (entity instanceof SloopEntity s && s.hasSwivelHarpoon());
        int figureheadType = (entity instanceof SloopEntity s) ? s.getFigureheadType() : 0;

        this.copperAnchors.visible      = hasCopper;
        this.lantern.visible            = hasBowLantern;
        this.swivelHarpoonStbd.visible  = hasHarpoon;
        this.swivelHarpoonPort.visible  = hasHarpoon;
        if (hasHarpoon) {
            float sway = Mth.sin(ageInTicks * 0.06F) * 0.10F;
            this.swivelHarpoonStbd.yRot = -0.10F + sway;
            this.swivelHarpoonPort.yRot =  0.10F - sway;
        }
        this.figureheadJade.visible     = (figureheadType == 1);
        this.figureheadIvory.visible    = (figureheadType == 2);
        this.figureheadAmmonite.visible = (figureheadType == 3);
        this.sternLanterns.visible      = !hasBanner;
    }

    public void renderCustomShip(Boat entity, PoseStack poseStack, VertexConsumer buffer,
                                 int packedLight, int packedOverlay) {
        int sailColorId = -1;
        int bowLantern = 0;
        int pennantColorId = -1;
        int figureheadType = 0;

        if (entity instanceof SloopEntity sloop) {
            sailColorId = sloop.getSailColor();
            bowLantern = sloop.getBowLanternType();
            figureheadType = sloop.getFigureheadType();
            if (sloop.getBannerStack().getItem() instanceof net.minecraft.world.item.BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        }

        int sailTint = (sailColorId >= 0) ? SloopModel.computeSailTintColor(sailColorId) : 0xFFFFFFFF;
        int pennantTint = (pennantColorId >= 0) ? SloopModel.computeSailTintColor(pennantColorId) : 0xFFFFFFFF;

        // 1. Monumental Sculpted Baroque Tumblehome 3-Deck Hull!
        ShipMeshHelper.renderLoftedHull(poseStack, buffer, packedLight, packedOverlay, HULL_STATIONS, 1.75F);

        // 2. Superstructure & Upgrades
        if (bowLantern > 0 || figureheadType > 0) {
            boolean prevL = this.lantern.visible;
            boolean prevSL = this.sternLanterns.visible;
            boolean prevJ = this.figureheadJade.visible;
            boolean prevI = this.figureheadIvory.visible;
            boolean prevA = this.figureheadAmmonite.visible;

            if (bowLantern > 0) { this.lantern.visible = false; this.sternLanterns.visible = false; }
            if (figureheadType > 0) {
                this.figureheadJade.visible = false;
                this.figureheadIvory.visible = false;
                this.figureheadAmmonite.visible = false;
            }
            this.root.render(poseStack, buffer, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            if (bowLantern > 0) {
                this.lantern.visible = prevL;
                this.sternLanterns.visible = prevSL;
                int lc = (bowLantern == 2) ? 0xFF88EEFF : 0xFFFFFFFF;
                if (prevL) this.lantern.render(poseStack, buffer, 0xF000F0, packedOverlay, ((lc >> 16) & 0xFF) / 255.0F, ((lc >> 8) & 0xFF) / 255.0F, (lc & 0xFF) / 255.0F, ((lc >>> 24) & 0xFF) / 255.0F);
                if (prevSL) this.sternLanterns.render(poseStack, buffer, 0xF000F0, packedOverlay, ((lc >> 16) & 0xFF) / 255.0F, ((lc >> 8) & 0xFF) / 255.0F, (lc & 0xFF) / 255.0F, ((lc >>> 24) & 0xFF) / 255.0F);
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

        float sqBelly = 4.6F + this.windAnim * 0.90F;
        float foreAftBelly = 2.6F + this.windAnim * 0.65F;

        // 3. Under-Bowsprit Billowing Spritsail (signature 18th-century Galleon detail!)
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -14.2F, -43.6F, 9.2F, 7.6F, 2.2F + this.windAnim * 0.4F,
                3.0F, 299.0F, 20.0F, 10.0F);

        // 4. Foremast Billowing Square Sails (Fore Course + Fore Topsail)
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -41.3F, -24.0F, 17.5F, 18.0F, sqBelly * 0.92F,
                3.0F, 269.0F, 34.0F, 9.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -57.6F, -23.6F, 12.5F, 11.2F, sqBelly * 0.78F,
                3.0F, 283.0F, 24.0F, 11.0F);

        // 5. Towering Mainmast: 3 Monumental Stacked Billowing Square Sails!
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -43.5F, -6.4F, 24.0F, 20.5F, sqBelly * 0.96F,
                3.0F, 211.0F, 48.0F, 10.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -60.4F, -5.7F, 19.0F, 12.2F, sqBelly * 0.85F,
                3.0F, 239.0F, 38.0F, 12.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -75.1F, -5.2F, 14.0F, 10.0F, sqBelly * 0.72F,
                3.0F, 255.0F, 28.0F, 10.0F);

        // 6. Mizzenmast Upper Billowing Square Topsail
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -57.5F, 16.9F, 10.0F, 10.0F, sqBelly * 0.68F,
                3.0F, 299.0F, 20.0F, 10.0F);

        // 7. Twin Huge Sunlit Billowing Bow Jibs (strictly disjoint: 2px+ clear of Fore Course & each other!)
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -34.8F, -31.5F,
                0.0F, -18.2F, -43.2F,
                0.0F, -19.6F, -31.5F,
                foreAftBelly);
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -49.8F, -30.1F,
                0.0F, -20.4F, -48.4F,
                0.0F, -29.8F, -37.2F,
                foreAftBelly * 1.10F);

        // 8. Main-to-Mizzen Inter-Mast Staysail (hugs inter_stay_aft cleanly from tip to tip!)
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -44.2F,  15.6F,
                0.0F, -24.7F,   0.8F,
                0.0F, -26.2F,  15.6F,
                foreAftBelly * 0.85F);

        // 9. Sunlit Curved Billowing Fore-and-Aft Royal Gaff Spanker Sail!
        poseStack.pushPose();
        this.spankerRig.translateAndRotate(poseStack);
        ShipMeshHelper.renderBillowingQuadSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F,  0.7F,  1.5F,
                0.0F, -6.2F, 15.8F,
                0.0F, 19.5F, 18.8F,
                0.0F, 19.5F,  1.5F,
                foreAftBelly * 1.25F);
        poseStack.popPose();

        // 10. Graceful Compact Waving Royal Pennants (Bow Jack + Mainmast + Mizzen)
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -29.8F, -49.6F,  8.0F, 2.0F, this.lastAgeInTicks + 12.0F);
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -85.6F,  -3.0F, 15.0F, 3.0F, this.lastAgeInTicks);
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -66.2F,  19.0F, 10.5F, 2.3F, this.lastAgeInTicks + 25.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                                int packedLight, int packedOverlay, float r, float g, float b, float a) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
