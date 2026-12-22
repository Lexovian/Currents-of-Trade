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
 * Sculpted Long, Narrow V-Hulled Naval Brigantine Model (v1.1.0 — Razor-Sleek Curved Hull + Billowing Sunlit Brigantine Rig)
 *   - Narrow, razor-sharp clipper-bow V-hull (L/W = 3.25) with sweeping low warship sheer & tapered stern
 *   - Authentic Brigantine Sail Plan with sunlit 3D wind-billowing sails:
 *       1) Square-Rigged Foremast (Billowing Fore Course + Topsail + Twin Swept Bow Jibs)
 *       2) Twin Billowing Inter-Mast Staysails
 *       3) Fore-and-Aft Gaff-Rigged Mainmast (Huge Curved Billowing Gaff Mainsail + Gaff Topsail + Waving Pennant)
 */
public class BrigModel extends EntityModel<Boat> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(CurrentsofTrade.MODID, "brig"), "main");

    /** Razor-sleek, narrow V-hull clipper warship cross-sections from knife bow (-31) to narrow transom (+22.8). */
    public static final ShipMeshHelper.HullStation[] HULL_STATIONS = new ShipMeshHelper.HullStation[]{
            new ShipMeshHelper.HullStation(-31.0F, 1.8F, 0.4F, -0.8F, 0.7F, -5.4F, 1.0F, -11.2F, -5.6F),
            new ShipMeshHelper.HullStation(-25.0F, 3.6F, 2.2F,  0.4F, 3.8F, -4.4F, 4.8F, -10.4F, -5.2F),
            new ShipMeshHelper.HullStation(-18.0F, 4.2F, 4.4F,  0.6F, 6.6F, -3.8F, 7.6F,  -9.4F, -4.4F),
            new ShipMeshHelper.HullStation( -8.0F, 4.4F, 5.2F,  0.8F, 7.6F, -3.6F, 8.4F,  -8.6F, -4.0F),
            new ShipMeshHelper.HullStation(  3.5F, 4.2F, 5.0F,  0.8F, 7.4F, -3.8F, 8.2F,  -8.8F, -4.0F),
            new ShipMeshHelper.HullStation(  4.3F, 4.2F, 4.9F,  0.8F, 7.3F, -3.8F, 8.1F,  -9.6F, -6.4F),
            new ShipMeshHelper.HullStation( 14.0F, 3.8F, 3.8F,  0.5F, 6.2F, -4.2F, 7.0F, -10.4F, -6.4F),
            new ShipMeshHelper.HullStation( 22.8F, 2.2F, 2.4F, -0.2F, 4.8F, -5.0F, 5.8F, -11.4F, -6.4F),
    };

    private final ModelPart gaffRig;
    private final ModelPart helmWheel;
    private final ModelPart copperAnchors;
    private final ModelPart lantern;
    private final ModelPart lanternBracket;
    private final ModelPart sternLantern;
    private final ModelPart swivelHarpoonStbd;
    private final ModelPart swivelHarpoonPort;
    private final ModelPart figureheadJade;
    private final ModelPart figureheadIvory;
    private final ModelPart figureheadAmmonite;
    private final ModelPart root;

    private float windAnim = 0.0F;
    private float lastAgeInTicks = 0.0F;

    public BrigModel(ModelPart root) {
        this.root               = root;
        this.gaffRig            = root.getChild("gaff_rig");
        this.helmWheel          = root.getChild("helm_wheel");
        this.copperAnchors      = root.getChild("copper_anchors");
        this.lantern            = root.getChild("lantern");
        this.lanternBracket     = root.getChild("lantern_bracket");
        this.sternLantern       = root.getChild("stern_lantern");
        this.swivelHarpoonStbd  = root.getChild("swivel_harpoon_stbd");
        this.swivelHarpoonPort  = root.getChild("swivel_harpoon_port");
        this.figureheadJade     = root.getChild("figurehead_jade");
        this.figureheadIvory    = root.getChild("figurehead_ivory");
        this.figureheadAmmonite = root.getChild("figurehead_ammonite");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // --- Knife-Sharp Clipper Bow, Steep Long Bowsprit & Twin Forestays ---
        // Tip at (-16.8, -45.5)
        root.addOrReplaceChild("bowsprit",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.95F, -0.95F, -17.0F, 1.9F, 1.9F, 18.2F),
                PartPose.offsetAndRotation(0.0F, -11.0F, -29.6F, -0.35F, 0.0F, 0.0F));

        // Inner Forestay: Foremast (-43.5, -17.4) -> Bowsprit mid (-14.8, -40.5): dy=28.7, dz=-23.1 -> len=36.8, rx=-0.678
        root.addOrReplaceChild("forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.32F, 0.0F, -0.32F, 0.64F, 36.8F, 0.64F),
                PartPose.offsetAndRotation(0.0F, -43.5F, -17.4F, -0.678F, 0.0F, 0.0F));

        // Outer Flying-Jib Stay: Fore topmast (-58.0, -17.0) -> Bowsprit tip (-16.6, -45.0): dy=41.4, dz=-28.0 -> len=50.0, rx=-0.595
        root.addOrReplaceChild("outer_forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.30F, 0.0F, -0.30F, 0.60F, 50.0F, 0.60F),
                PartPose.offsetAndRotation(0.0F, -58.0F, -17.0F, -0.595F, 0.0F, 0.0F));

        root.addOrReplaceChild("stempost",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.9F, -12.2F, -32.2F, 1.8F, 12.2F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("naval_bow_spur",
                CubeListBuilder.create()
                        .texOffs(4, 436).addBox(-0.8F, -5.6F, -36.6F, 1.6F, 2.4F, 4.4F)
                        .texOffs(4, 436).addBox(-0.5F, -4.8F, -39.6F, 1.0F, 1.4F, 3.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("lantern",
                CubeListBuilder.create()
                        .texOffs(274, 434).addBox(-0.5F, -15.8F, -45.0F, 1.0F, 1.0F, 1.0F)
                        .texOffs(258, 434).addBox(-1.5F, -14.8F, -46.0F, 3.0F, 1.0F, 3.0F)
                        .texOffs(258, 440).addBox(-1.5F, -13.8F, -46.0F, 3.0F, 3.0F, 3.0F)
                        .texOffs(258, 448).addBox(-1.5F, -10.8F, -46.0F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- 6 Broadside Naval Cannons poking cleanly out of the curved slender waist + brass gunport lids ---
        root.addOrReplaceChild("broadside_cannons",
                CubeListBuilder.create()
                        // Port cannons (seated inside waist planking so zero floating gap)
                        .texOffs(4, 436).addBox( -9.8F, -6.4F, -14.4F, 2.9F, 1.5F, 1.5F)
                        .texOffs(4, 436).addBox(-10.2F, -6.2F,  -7.0F, 2.9F, 1.5F, 1.5F)
                        .texOffs(4, 436).addBox(-10.0F, -6.2F,   0.4F, 2.9F, 1.5F, 1.5F)
                        .texOffs(388, 340).addBox( -8.8F, -7.4F, -14.6F, 1.6F, 0.8F, 1.9F)
                        .texOffs(388, 340).addBox( -9.2F, -7.2F,  -7.2F, 1.6F, 0.8F, 1.9F)
                        .texOffs(388, 340).addBox( -9.0F, -7.2F,   0.2F, 1.6F, 0.8F, 1.9F)
                        // Starboard cannons
                        .texOffs(4, 436).addBox(  6.9F, -6.4F, -14.4F, 2.9F, 1.5F, 1.5F)
                        .texOffs(4, 436).addBox(  7.3F, -6.2F,  -7.0F, 2.9F, 1.5F, 1.5F)
                        .texOffs(4, 436).addBox(  7.1F, -6.2F,   0.4F, 2.9F, 1.5F, 1.5F)
                        .texOffs(388, 340).addBox(  7.2F, -7.4F, -14.6F, 1.6F, 0.8F, 1.9F)
                        .texOffs(388, 340).addBox(  7.6F, -7.2F,  -7.2F, 1.6F, 0.8F, 1.9F)
                        .texOffs(388, 340).addBox(  7.4F, -7.2F,   0.2F, 1.6F, 0.8F, 1.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("crew_benches",
                CubeListBuilder.create().texOffs(4, 116)
                        .addBox(-5.8F, -5.4F, -11.0F, 2.4F, 1.4F, 3.6F)
                        .addBox( 3.4F, -5.4F, -11.0F, 2.4F, 1.4F, 3.6F)
                        .addBox(-5.8F, -5.4F,  -4.0F, 2.4F, 1.4F, 3.6F)
                        .addBox( 3.4F, -5.4F,  -4.0F, 2.4F, 1.4F, 3.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("copper_anchors",
                CubeListBuilder.create().texOffs(4, 436)
                        .addBox(-6.5F, -8.2F, -21.2F, 1.1F, 5.6F, 1.1F)
                        .addBox(-6.6F, -2.6F, -23.0F, 1.3F, 1.4F, 4.6F)
                        .addBox( 5.4F, -8.2F, -21.2F, 1.1F, 5.6F, 1.1F)
                        .addBox( 5.3F, -2.6F, -23.0F, 1.3F, 1.4F, 4.6F),
                PartPose.ZERO);

        // =====================================================================
        // MAST 1: SQUARE-RIGGED FOREMAST (Z = -16.0 — 2 Billowing Square Sails + Fighting Top)
        // =====================================================================
        root.addOrReplaceChild("fore_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.35F, -45.5F, -17.35F, 2.7F, 40.3F, 2.7F)
                        .texOffs(260, 116).addBox(-0.85F, -61.0F, -16.85F, 1.7F, 15.5F, 1.7F)
                        .texOffs(388, 436).addBox(-2.8F,  -5.2F, -18.8F, 5.6F,  1.2F, 5.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_top",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-3.5F, -44.2F, -19.5F, 7.0F, 1.1F, 7.0F)
                        .addBox(-3.5F, -46.2F, -19.5F, 7.0F, 2.0F, 0.8F)
                        .addBox(-3.5F, -46.2F, -13.3F, 7.0F, 2.0F, 0.8F)
                        .addBox(-3.5F, -46.2F, -18.7F, 0.8F, 2.0F, 5.4F)
                        .addBox( 2.7F, -46.2F, -18.7F, 0.8F, 2.0F, 5.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_yard_1",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-18.0F, -40.2F, -19.1F, 36.0F, 1.6F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_yard_2",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-13.0F, -56.4F, -18.5F, 26.0F, 1.3F, 1.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("fore_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -16.9F, 0.8F, 35.0F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -14.9F, 0.8F, 35.0F, 0.8F),
                PartPose.offsetAndRotation(-1.4F, -41.5F, 0.0F, 0.0F, 0.0F, 0.18F));

        root.addOrReplaceChild("fore_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -16.9F, 0.8F, 35.0F, 0.8F)
                        .texOffs(388, 228).addBox(-0.4F, 0.0F, -14.9F, 0.8F, 35.0F, 0.8F),
                PartPose.offsetAndRotation(1.4F, -41.5F, 0.0F, 0.0F, 0.0F, -0.18F));

        // --- Inter-Mast Diagonal Stays ---
        root.addOrReplaceChild("main_stay_lower",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.30F, 0.0F, -0.30F, 0.60F, 34.45F, 0.60F),
                PartPose.offsetAndRotation(0.0F, -43.5F, 4.0F, -0.570F, 0.0F, 0.0F));

        root.addOrReplaceChild("main_stay_upper",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.28F, 0.0F, -0.28F, 0.56F, 28.39F, 0.56F),
                PartPose.offsetAndRotation(0.0F, -62.5F, 4.5F, -0.738F, 0.0F, 0.0F));

        // =====================================================================
        // MAST 2: FORE-AND-AFT GAFF-RIGGED MAINMAST (Z = +5.5 — TRUE BRIGANTINE!)
        // =====================================================================
        root.addOrReplaceChild("main_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.45F, -47.0F, 4.05F, 2.9F, 40.5F, 2.9F)
                        .texOffs(260, 116).addBox(-0.90F, -67.0F, 4.60F, 1.8F, 20.0F, 1.8F)
                        .texOffs(388, 436).addBox(-2.8F,  -6.5F, 2.7F,  5.6F,  1.2F, 5.6F)
                        .texOffs(388, 340).addBox(-0.45F, -72.0F, 5.05F, 0.9F,  5.0F, 0.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_crosstrees",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-4.0F, -46.8F, 4.7F, 8.0F, 1.0F, 1.6F)
                        .addBox(-1.6F, -46.8F, 2.9F, 3.2F, 1.0F, 1.8F)
                        .addBox(-1.6F, -46.8F, 6.3F, 3.2F, 1.0F, 1.8F),
                PartPose.ZERO);

        PartDefinition gaffRigDef = root.addOrReplaceChild("gaff_rig",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-0.8F, 24.5F, 1.0F, 1.6F, 1.6F, 21.5F),
                PartPose.offset(0.0F, -41.5F, 5.5F));
        gaffRigDef.addOrReplaceChild("gaff_spar",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.65F, -0.65F, 1.0F, 1.3F, 1.3F, 19.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.42F, 0.0F, 0.0F));

        root.addOrReplaceChild("main_shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, 4.0F, 0.9F, 37.0F, 0.9F)
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, 6.4F, 0.9F, 37.0F, 0.9F),
                PartPose.offsetAndRotation(-1.45F, -45.5F, 0.0F, 0.0F, 0.0F, 0.18F));

        root.addOrReplaceChild("main_shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, 4.0F, 0.9F, 37.0F, 0.9F)
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, 6.4F, 0.9F, 37.0F, 0.9F),
                PartPose.offsetAndRotation(1.45F, -45.5F, 0.0F, 0.0F, 0.0F, -0.18F));

        // --- Low Sweeping Quarterdeck Bulkhead, Steering Wheel & Stern Details ---
        root.addOrReplaceChild("cabin_bulkhead",
                CubeListBuilder.create().texOffs(260, 4)
                        .addBox(-6.6F, -6.4F, 3.8F, 13.2F, 2.4F, 0.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("helm_stand",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-0.9F, -11.2F, 11.2F, 1.8F, 4.8F, 1.4F),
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
                PartPose.offset(0.0F, -9.9F, 13.1F));

        root.addOrReplaceChild("stern_windows",
                CubeListBuilder.create().texOffs(130, 448)
                        .addBox(-4.5F, -10.4F, 22.8F, 9.0F, 4.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_taffrail",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-6.0F, -12.6F, 21.8F, 12.0F, 1.2F, 1.3F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_crest",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-3.6F, -14.6F, 22.1F, 7.2F, 2.0F, 0.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("rudder_post",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.8F, -4.0F, 22.8F, 1.6F, 9.5F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("lantern_bracket",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-0.5F, -14.4F, 22.9F, 1.0F, 2.4F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_lantern",
                CubeListBuilder.create()
                        .texOffs(306, 434).addBox(-0.5F, -16.2F, 25.5F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox(-1.5F, -15.2F, 24.5F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox(-1.5F, -14.2F, 24.5F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox(-1.5F, -11.2F, 24.5F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- Twin Port & Starboard Brass Swivel Harpoons ---
        CubeListBuilder harpoonGeom = CubeListBuilder.create()
                .texOffs(388, 436).addBox(-1.1F, -1.2F, -1.1F, 2.2F, 1.2F, 2.2F)
                .texOffs(388, 340).addBox(-0.5F, -3.4F, -0.5F, 1.0F, 2.2F, 1.0F)
                .texOffs(388, 340).addBox(-0.8F, -5.0F, -4.2F, 1.6F, 1.6F, 6.2F)
                .texOffs(388, 436).addBox(-0.4F, -4.6F,  2.0F, 0.8F, 0.8F, 2.2F)
                .texOffs(4, 436).addBox(-0.3F, -4.5F, -7.8F, 0.6F, 0.6F, 3.6F)
                .texOffs(4, 436).addBox(-0.9F, -4.5F, -9.2F, 1.8F, 0.6F, 1.4F);
        root.addOrReplaceChild("swivel_harpoon_stbd", harpoonGeom, PartPose.offset( 4.2F, -10.4F, -24.5F));
        root.addOrReplaceChild("swivel_harpoon_port", harpoonGeom, PartPose.offset(-4.2F, -10.4F, -24.5F));

        // --- Ship Figureheads ---
        root.addOrReplaceChild("figurehead_jade",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.6F, -1.8F, -2.6F, 3.2F, 3.6F, 2.6F)
                        .texOffs(260, 228).addBox(-2.6F, -3.2F, -1.8F, 5.2F, 1.4F, 1.6F)
                        .texOffs(260, 228).addBox(-1.2F, -5.6F, -2.6F, 2.4F, 2.4F, 2.4F),
                PartPose.offset(0.0F, -8.6F, -32.2F));

        root.addOrReplaceChild("figurehead_ivory",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.4F, -1.4F, -2.4F, 2.8F, 2.8F, 2.4F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -6.8F, 2.0F, 2.0F, 4.4F)
                        .texOffs(260, 228).addBox(-0.65F, -0.65F, -11.2F, 1.3F, 1.3F, 4.4F),
                PartPose.offset(0.0F, -8.6F, -32.2F));

        root.addOrReplaceChild("figurehead_ammonite",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-2.2F, -2.2F, -2.4F, 4.4F, 4.4F, 2.4F)
                        .texOffs(260, 228).addBox(-1.4F, -3.2F, -3.4F, 2.8F, 6.4F, 1.0F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -4.4F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, -8.6F, -32.2F));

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

        this.gaffRig.yRot = 0.16F + Mth.sin(ageInTicks * (windSpeed * 1.15F)) * 0.06F;

        float turnRate = entity.getYRot() - entity.yRotO;
        if (Math.abs(turnRate) > 0.05F) {
            this.helmWheel.zRot = -Mth.clamp(turnRate * 0.3F, -1.5F, 1.5F);
        } else if (entity.getDeltaMovement().lengthSqr() > 0.001) {
            this.helmWheel.zRot = Mth.sin(ageInTicks * 0.12F) * 0.15F;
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

        this.lanternBracket.visible     = !hasBanner;
        this.sternLantern.visible       = !hasBanner;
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

        // 1. Sculpted, Narrow V-Hulled Clipper Warship Hull
        ShipMeshHelper.renderLoftedHull(poseStack, buffer, packedLight, packedOverlay, HULL_STATIONS, 1.50F);

        // 2. Superstructure & Upgrades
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

        float sqBelly = 4.0F + this.windAnim * 0.85F;
        float foreAftBelly = 2.6F + this.windAnim * 0.70F;

        // 3. Square-Rigged Foremast: 2 Sunlit Billowing Square Sails
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -38.6F, -18.5F, 17.0F, 18.0F, sqBelly,
                3.0F, 255.0F, 34.0F, 9.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -55.0F, -18.0F, 12.0F, 11.0F, sqBelly * 0.82F,
                3.0F, 269.0F, 24.0F, 11.0F);

        // 4. Twin Swept Sunlit Billowing Triangular Bow Jibs (strictly disjoint: 2px+ clear of Fore Course & each other!)
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -33.2F, -25.7F,
                0.0F, -15.6F, -39.8F,
                0.0F, -17.2F, -25.7F,
                foreAftBelly);
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -46.8F, -24.6F,
                0.0F, -17.4F, -44.4F,
                0.0F, -27.2F, -31.8F,
                foreAftBelly * 1.10F);

        // 5. Twin Sunlit Billowing Inter-Mast Staysails
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -40.8F,   2.2F,
                0.0F, -18.2F, -12.2F,
                0.0F, -19.2F,   2.4F,
                foreAftBelly * 0.90F);
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -60.2F,   2.4F,
                0.0F, -44.2F, -12.0F,
                0.0F, -46.5F,   2.4F,
                foreAftBelly * 0.95F);

        // 6. Iconic Brigantine Sunlit Curved Billowing GAFF MAINSAIL + GAFF TOPSAIL!
        poseStack.pushPose();
        this.gaffRig.translateAndRotate(poseStack);
        ShipMeshHelper.renderBillowingQuadSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F,  0.7F,  1.5F,
                0.0F, -7.2F, 18.6F,
                0.0F, 24.5F, 21.5F,
                0.0F, 24.5F,  1.5F,
                foreAftBelly * 1.35F);
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -23.5F,  1.2F,
                0.0F,  -8.4F, 18.2F,
                0.0F,  -0.8F,  1.2F,
                foreAftBelly * 0.85F);
        poseStack.popPose();

        // 7. Compact Waving Naval Battle Pennant (no stiff white stick!)
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -71.2F, 5.5F, 13.5F, 2.8F, this.lastAgeInTicks);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                                int packedLight, int packedOverlay, float r, float g, float b, float a) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
