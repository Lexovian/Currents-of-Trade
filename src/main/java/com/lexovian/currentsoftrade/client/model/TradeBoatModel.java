package com.lexovian.currentsoftrade.client.model;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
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
 * Sculpted Mediterranean Merchant Caravel / Trade Ship Model (v1.1.0 — Curved Wine-Hull + Billowing Sunlit Sails)
 *   - Graceful, swan-sheered curved terracotta-mahogany hull with wide flared bow & tapered gallery stern
 *   - Iconic Crimson-Cream-Gold Striped Merchant Pavilion Canopy with 4 golden finials & guild shields
 *   - 2-Masted Caravel Rig:
 *       1) Tall Square-Rigged Mainmast (Sunlit Billowing Mainsail + Topsail + Crow's Nest) + Clear Triangular Bow Jib
 *       2) Aft Mizzenmast with Diagonal Lateen Yard & Large Sunlit Billowing Triangular Lateen Sail
 */
public class TradeBoatModel extends EntityModel<Boat> {

    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(CurrentsofTrade.MODID, "trade_boat"), "main");

    /** Graceful curved Mediterranean Caravel cross-sections from swan bow (-29.5) to gilded stern (+22.8). */
    public static final ShipMeshHelper.HullStation[] HULL_STATIONS = new ShipMeshHelper.HullStation[]{
            new ShipMeshHelper.HullStation(-29.5F, 1.8F, 0.5F, -0.8F, 0.9F, -5.2F, 1.4F, -11.4F, -6.2F),
            new ShipMeshHelper.HullStation(-24.5F, 3.6F, 3.4F,  0.4F, 5.6F, -4.2F, 6.4F, -10.4F, -5.8F),
            new ShipMeshHelper.HullStation(-18.5F, 4.2F, 5.8F,  0.8F, 8.2F, -3.8F, 9.2F,  -9.2F, -4.4F),
            new ShipMeshHelper.HullStation( -9.0F, 4.4F, 6.6F,  0.8F, 9.0F, -3.6F, 9.6F,  -8.4F, -4.0F),
            new ShipMeshHelper.HullStation(  0.6F, 4.2F, 6.4F,  0.8F, 8.8F, -3.8F, 9.4F,  -8.6F, -4.0F),
            new ShipMeshHelper.HullStation(  1.4F, 4.2F, 6.3F,  0.8F, 8.7F, -3.8F, 9.3F, -10.8F, -6.5F),
            new ShipMeshHelper.HullStation( 13.0F, 3.8F, 5.2F,  0.6F, 7.8F, -4.2F, 8.4F, -11.4F, -6.5F),
            new ShipMeshHelper.HullStation( 22.8F, 2.2F, 3.4F, -0.2F, 6.0F, -5.0F, 7.2F, -12.4F, -6.5F),
    };

    private final ModelPart mizzenLateen;
    private final ModelPart helmWheel;
    private final ModelPart merchantCargo;
    private final ModelPart tradeFigurehead;
    private final ModelPart bowLantern;
    private final ModelPart lanternBracket;
    private final ModelPart sternLantern;
    private final ModelPart drydockAnchors;
    private final ModelPart swivelHarpoon;
    private final ModelPart figureheadJade;
    private final ModelPart figureheadIvory;
    private final ModelPart figureheadAmmonite;
    private final ModelPart root;

    private float windAnim = 0.0F;
    private float lastAgeInTicks = 0.0F;

    public TradeBoatModel(ModelPart root) {
        this.root               = root;
        this.mizzenLateen       = root.getChild("mizzen_lateen");
        this.helmWheel          = root.getChild("helm_wheel");
        this.merchantCargo      = root.getChild("merchant_cargo");
        this.tradeFigurehead    = root.getChild("trade_figurehead");
        this.bowLantern         = root.getChild("bow_lantern");
        this.lanternBracket     = root.getChild("lantern_bracket");
        this.sternLantern       = root.getChild("stern_lantern");
        this.drydockAnchors     = root.getChild("drydock_anchors");
        this.swivelHarpoon      = root.getChild("swivel_harpoon");
        this.figureheadJade     = root.getChild("figurehead_jade");
        this.figureheadIvory    = root.getChild("figurehead_ivory");
        this.figureheadAmmonite = root.getChild("figurehead_ammonite");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // --- Ornate Curved Caravel Bow, Angled Bowsprit, Forestay, Golden Figurehead & Bow Lantern ---
        // Bowsprit tip at (-14.4, -40.2)
        root.addOrReplaceChild("bowsprit",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.95F, -0.95F, -12.8F, 1.9F, 1.9F, 14.0F),
                PartPose.offsetAndRotation(0.0F, -11.0F, -28.0F, -0.27F, 0.0F, 0.0F));

        // Forestay from Mainmast (-50.5, -14.5) -> Bowsprit tip (-14.2, -39.6): dy=36.3, dz=-25.1 -> len=44.1, rx=-0.605
        root.addOrReplaceChild("forestay",
                CubeListBuilder.create().texOffs(388, 228)
                        .addBox(-0.32F, 0.0F, -0.32F, 0.64F, 44.1F, 0.64F),
                PartPose.offsetAndRotation(0.0F, -50.5F, -14.5F, -0.605F, 0.0F, 0.0F));

        root.addOrReplaceChild("stempost",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-1.0F, -12.4F, -30.8F, 2.0F, 12.4F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("trade_figurehead",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-1.4F, -10.8F, -33.2F, 2.8F, 4.0F, 2.4F)
                        .addBox(-0.9F, -13.0F, -33.8F, 1.8F, 2.2F, 2.0F)
                        .addBox(-2.6F, -10.4F, -32.4F, 1.2F, 1.4F, 1.4F)
                        .addBox( 1.4F, -10.4F, -32.4F, 1.2F, 1.4F, 1.4F),
                PartPose.ZERO);

        // Bow Lantern hanging cleanly below bowsprit tip (ZERO overlap with jib!)
        root.addOrReplaceChild("bow_lantern",
                CubeListBuilder.create()
                        .texOffs(274, 434).addBox(-0.5F, -13.6F, -39.4F, 1.0F, 1.0F, 1.0F)
                        .texOffs(258, 434).addBox(-1.5F, -12.6F, -40.4F, 3.0F, 1.0F, 3.0F)
                        .texOffs(258, 440).addBox(-1.5F, -11.6F, -40.4F, 3.0F, 3.0F, 3.0F)
                        .texOffs(258, 448).addBox(-1.5F,  -8.6F, -40.4F, 3.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // --- Merchant Cargo Crates, Barrels & Anchors ---
        root.addOrReplaceChild("merchant_cargo",
                CubeListBuilder.create()
                        .texOffs(4, 340).addBox(-5.6F, -8.6F, -8.5F, 4.6F, 4.6F, 4.6F)
                        .texOffs(132, 340).addBox( 1.0F, -8.4F, -8.2F, 4.4F, 4.4F, 4.4F)
                        .texOffs(260, 340).addBox(-4.8F, -12.4F, -7.8F, 3.4F, 3.8F, 3.4F)
                        .texOffs(4, 340).addBox(-2.8F, -8.0F, -23.6F, 5.6F, 2.2F, 3.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("drydock_anchors",
                CubeListBuilder.create().texOffs(4, 436)
                        .addBox(-8.6F, -8.0F, -21.2F, 1.2F, 5.8F, 1.2F)
                        .addBox(-8.7F, -2.2F, -23.0F, 1.4F, 1.5F, 4.8F)
                        .addBox( 7.4F, -8.0F, -21.2F, 1.2F, 5.8F, 1.2F)
                        .addBox( 7.3F, -2.2F, -23.0F, 1.4F, 1.5F, 4.8F),
                PartPose.ZERO);

        // =====================================================================
        // MAST 1: TALL SQUARE-RIGGED MAINMAST (Z = -13.0) + Crow's Nest
        // =====================================================================
        root.addOrReplaceChild("main_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.6F, -52.0F, -14.6F, 3.2F, 46.8F, 3.2F)
                        .texOffs(260, 116).addBox(-1.0F, -68.5F, -14.0F, 2.0F, 16.5F, 2.0F)
                        .texOffs(388, 436).addBox(-3.4F,  -5.2F, -16.4F, 6.8F,  1.2F, 6.8F)
                        .texOffs(388, 340).addBox(-0.5F, -74.0F, -13.5F, 1.0F,  5.5F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("crows_nest",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-4.2F, -51.5F, -17.2F, 8.4F, 1.1F, 8.4F)
                        .addBox(-4.2F, -54.2F, -17.2F, 8.4F, 2.7F, 0.85F)
                        .addBox(-4.2F, -54.2F,  -9.65F, 8.4F, 2.7F, 0.85F)
                        .addBox(-4.2F, -54.2F, -16.35F, 0.85F, 2.7F, 6.7F)
                        .addBox( 3.35F,-54.2F, -16.35F, 0.85F, 2.7F, 6.7F),
                PartPose.ZERO);

        root.addOrReplaceChild("main_yard",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-21.5F, -48.7F, -16.5F, 43.0F, 1.9F, 1.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("top_yard",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-15.5F, -64.3F, -15.5F, 31.0F, 1.5F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("shrouds_port",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -14.7F, 0.9F, 39.2F, 0.9F)
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -12.1F, 0.9F, 39.2F, 0.9F),
                PartPose.offsetAndRotation(-1.6F, -46.0F, 0.0F, 0.0F, 0.0F, 0.21F));

        root.addOrReplaceChild("shrouds_stbd",
                CubeListBuilder.create()
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -14.7F, 0.9F, 39.2F, 0.9F)
                        .texOffs(388, 228).addBox(-0.45F, 0.0F, -12.1F, 0.9F, 39.2F, 0.9F),
                PartPose.offsetAndRotation(1.6F, -46.0F, 0.0F, 0.0F, 0.0F, -0.21F));

        // =====================================================================
        // MAST 2: AFT MIZZENMAST (Z = +18.2) WITH DIAGONAL LATEEN YARD SPAR
        // =====================================================================
        root.addOrReplaceChild("mizzen_mast",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-1.1F, -49.0F, 17.1F, 2.2F, 41.5F, 2.2F)
                        .texOffs(388, 436).addBox(-2.2F,  -7.5F, 16.0F, 4.4F,  1.0F, 4.4F)
                        .texOffs(388, 340).addBox(-0.4F, -53.5F, 17.8F, 0.8F,  4.5F, 0.8F),
                PartPose.ZERO);

        root.addOrReplaceChild("mizzen_lateen",
                CubeListBuilder.create()
                        .texOffs(260, 116).addBox(-0.7F, -0.7F, -15.5F, 1.4F, 1.4F, 31.0F),
                PartPose.offsetAndRotation(0.0F, -40.5F, 18.0F, 0.48F, 0.0F, 0.0F));

        // --- Quarterdeck Step, Striped Merchant Pavilion Canopy, Guild Shields & Ledger Desk ---
        root.addOrReplaceChild("cabin_bulkhead",
                CubeListBuilder.create().texOffs(260, 4)
                        .addBox(-7.4F, -6.5F, 0.8F, 14.8F, 2.5F, 0.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("quarterdeck_stairs",
                CubeListBuilder.create().texOffs(4, 116)
                        .addBox(-6.8F, -5.2F, -1.0F, 2.8F, 1.2F, 1.8F),
                PartPose.ZERO);

        // Iconic Crimson-Cream-Gold Striped Merchant Pavilion Canopy with 4 Golden Finials!
        root.addOrReplaceChild("merchant_canopy",
                CubeListBuilder.create()
                        .texOffs(388, 340).addBox(-7.8F, -19.2F,  3.2F, 1.0F, 8.2F, 1.0F)
                        .texOffs(388, 340).addBox( 6.8F, -19.2F,  3.2F, 1.0F, 8.2F, 1.0F)
                        .texOffs(388, 340).addBox(-7.2F, -19.2F, 13.8F, 1.0F, 7.8F, 1.0F)
                        .texOffs(388, 340).addBox( 6.2F, -19.2F, 13.8F, 1.0F, 7.8F, 1.0F)
                        // Roof (18x1x14) -> (384, 112)
                        .texOffs(384, 112).addBox(-9.0F, -20.2F,  2.0F, 18.0F, 1.0F, 14.0F)
                        // Golden Corner Pavilion Finials
                        .texOffs(388, 340).addBox(-8.6F, -22.2F,  2.4F, 1.2F, 2.0F, 1.2F)
                        .texOffs(388, 340).addBox( 7.4F, -22.2F,  2.4F, 1.2F, 2.0F, 1.2F)
                        .texOffs(388, 340).addBox(-8.6F, -22.2F, 14.4F, 1.2F, 2.0F, 1.2F)
                        .texOffs(388, 340).addBox( 7.4F, -22.2F, 14.4F, 1.2F, 2.0F, 1.2F)
                        // Side & Front/Back Valances
                        .texOffs(384, 132).addBox(-9.0F, -19.2F,  2.0F,  1.0F, 3.0F, 14.0F)
                        .texOffs(384, 132).addBox( 8.0F, -19.2F,  2.0F,  1.0F, 3.0F, 14.0F)
                        .texOffs(384, 156).addBox(-8.0F, -19.2F,  2.0F, 16.0F, 3.0F,  1.0F)
                        .texOffs(384, 156).addBox(-8.0F, -19.2F, 15.0F, 16.0F, 3.0F,  1.0F),
                PartPose.ZERO);

        // Decorative Crimson & Gold Guild Shield Plaques bolted flush onto the curved waist
        root.addOrReplaceChild("guild_shields",
                CubeListBuilder.create()
                        .texOffs(260, 308).addBox(-10.0F, -7.8F, -9.8F, 1.2F, 2.8F, 3.4F)
                        .texOffs(260, 308).addBox( -9.9F, -7.8F, -3.6F, 1.2F, 2.8F, 3.4F)
                        .texOffs(260, 308).addBox(  8.8F, -7.8F, -9.8F, 1.2F, 2.8F, 3.4F)
                        .texOffs(260, 308).addBox(  8.7F, -7.8F, -3.6F, 1.2F, 2.8F, 3.4F),
                PartPose.ZERO);

        root.addOrReplaceChild("merchant_desk",
                CubeListBuilder.create()
                        .texOffs(388, 436).addBox(3.4F, -10.6F, 3.5F, 3.6F, 4.1F, 3.6F)
                        .texOffs(388, 340).addBox(3.9F, -11.6F, 4.0F, 2.6F, 1.0F, 2.6F)
                        .texOffs(4, 340).addBox(3.6F, -9.7F, 8.2F, 3.2F, 3.2F, 3.2F),
                PartPose.ZERO);

        // --- Steering Wheel & Pedestal (compact for clear first-person visibility!) ---
        root.addOrReplaceChild("helm_stand",
                CubeListBuilder.create().texOffs(388, 436)
                        .addBox(-0.9F, -11.3F, 8.0F, 1.8F, 4.8F, 1.4F),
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
                PartPose.offset(0.0F, -10.0F, 9.9F));

        // --- Gilded Stern Window, Taffrail, Crest, Rudder & Stern Lantern ---
        root.addOrReplaceChild("stern_windows",
                CubeListBuilder.create().texOffs(130, 448)
                        .addBox(-5.0F, -11.4F, 22.8F, 10.0F, 4.0F, 1.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_taffrail",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-7.4F, -13.8F, 21.6F, 14.8F, 1.4F, 1.5F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_crest",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-4.0F, -16.1F, 22.0F, 8.0F, 2.3F, 0.9F),
                PartPose.ZERO);

        root.addOrReplaceChild("rudder_post",
                CubeListBuilder.create().texOffs(260, 116)
                        .addBox(-0.8F, -4.0F, 22.8F, 1.6F, 9.5F, 2.0F),
                PartPose.ZERO);

        root.addOrReplaceChild("lantern_bracket",
                CubeListBuilder.create().texOffs(388, 340)
                        .addBox(-0.5F, -15.4F, 22.9F, 1.0F, 2.4F, 1.6F),
                PartPose.ZERO);

        root.addOrReplaceChild("stern_lantern",
                CubeListBuilder.create()
                        .texOffs(306, 434).addBox(-0.5F, -17.1F, 25.5F, 1.0F, 1.0F, 1.0F)
                        .texOffs(290, 434).addBox(-1.5F, -16.1F, 24.5F, 3.0F, 1.0F, 3.0F)
                        .texOffs(290, 440).addBox(-1.5F, -15.1F, 24.5F, 3.0F, 3.0F, 3.0F)
                        .texOffs(290, 448).addBox(-1.5F, -12.1F, 24.5F, 3.0F, 1.0F, 3.0F),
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
                PartPose.offset(5.2F, -10.4F, -24.0F));

        // --- Custom Ship Figureheads (mounted cleanly beneath the angled bowsprit!) ---
        root.addOrReplaceChild("figurehead_jade",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.6F, -1.8F, -2.6F, 3.2F, 3.6F, 2.6F)
                        .texOffs(260, 228).addBox(-2.6F, -3.2F, -1.8F, 5.2F, 1.4F, 1.6F)
                        .texOffs(260, 228).addBox(-1.2F, -5.6F, -2.6F, 2.4F, 2.4F, 2.4F),
                PartPose.offset(0.0F, -8.4F, -31.0F));

        root.addOrReplaceChild("figurehead_ivory",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-1.4F, -1.4F, -2.4F, 2.8F, 2.8F, 2.4F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -6.8F, 2.0F, 2.0F, 4.4F)
                        .texOffs(260, 228).addBox(-0.65F, -0.65F, -11.2F, 1.3F, 1.3F, 4.4F),
                PartPose.offset(0.0F, -8.4F, -31.0F));

        root.addOrReplaceChild("figurehead_ammonite",
                CubeListBuilder.create()
                        .texOffs(260, 228).addBox(-2.2F, -2.2F, -2.4F, 4.4F, 4.4F, 2.4F)
                        .texOffs(260, 228).addBox(-1.4F, -3.2F, -3.4F, 2.8F, 6.4F, 1.0F)
                        .texOffs(260, 228).addBox(-1.0F, -1.0F, -4.4F, 2.0F, 2.0F, 1.0F),
                PartPose.offset(0.0F, -8.4F, -31.0F));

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

        this.mizzenLateen.yRot = 0.16F + Mth.sin(ageInTicks * (windSpeed * 1.25F)) * 0.06F;

        float turnRate = entity.getYRot() - entity.yRotO;
        if (Math.abs(turnRate) > 0.05F) {
            this.helmWheel.zRot = -Mth.clamp(turnRate * 0.3F, -1.5F, 1.5F);
        } else if (entity.getDeltaMovement().lengthSqr() > 0.001) {
            this.helmWheel.zRot = Mth.sin(ageInTicks * 0.12F) * 0.15F;
        } else {
            this.helmWheel.zRot = 0.0F;
        }

        boolean hasHarpoon = (entity instanceof TradeBoatEntity t && t.hasSwivelHarpoon());
        boolean drydockReinforced = (entity instanceof TradeBoatEntity t && (t.isSyncedDrydockReinforced() || t.hasCopperHull()));
        boolean hasBanner = (entity instanceof TradeBoatEntity t && !t.getBannerStack().isEmpty());
        boolean hasBowLantern = !(entity instanceof TradeBoatEntity t) || t.isWanderingTraderShip() || (!t.isPlayerPlacedIdle() && !t.isPlayerControlled()) || t.getBowLanternType() > 0;
        int figureheadType = (entity instanceof TradeBoatEntity t) ? t.getFigureheadType() : 0;

        this.merchantCargo.visible      = true;
        this.drydockAnchors.visible     = drydockReinforced;
        this.bowLantern.visible         = hasBowLantern;
        this.tradeFigurehead.visible    = (figureheadType == 0);
        this.figureheadJade.visible     = (figureheadType == 1);
        this.figureheadIvory.visible    = (figureheadType == 2);
        this.figureheadAmmonite.visible = (figureheadType == 3);
        this.lanternBracket.visible     = !hasBanner;
        this.sternLantern.visible       = !hasBanner;
        this.swivelHarpoon.visible      = hasHarpoon;
        if (hasHarpoon) {
            this.swivelHarpoon.yRot = -0.08F + Mth.sin(ageInTicks * 0.06F) * 0.10F;
        }
    }

    public void renderCustomShip(Boat entity, PoseStack poseStack, VertexConsumer buffer,
                                 int packedLight, int packedOverlay) {
        int sailColorId = -1;
        int pennantColorId = -1;
        int bowLanternType = 0;
        int figureheadType = 0;

        if (entity instanceof TradeBoatEntity trade) {
            sailColorId = trade.getSailColor();
            bowLanternType = trade.getBowLanternType();
            figureheadType = trade.getFigureheadType();
            if (trade.getBannerStack().getItem() instanceof net.minecraft.world.item.BannerItem bannerItem) {
                pennantColorId = bannerItem.getColor().getId();
            } else if (sailColorId >= 0) {
                pennantColorId = sailColorId;
            }
        }

        int sailTint = (sailColorId >= 0) ? SloopModel.computeSailTintColor(sailColorId) : 0xFFFFFFFF;
        int pennantTint = (pennantColorId >= 0) ? SloopModel.computeSailTintColor(pennantColorId) : 0xFFFFFFFF;

        // 1. Sculpted Mediterranean Wine-Hull Caravel Body
        ShipMeshHelper.renderLoftedHull(poseStack, buffer, packedLight, packedOverlay, HULL_STATIONS, 1.60F);

        // 2. Superstructure, Pavilion Canopy & Upgrades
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

        float sqBelly = 4.2F + this.windAnim * 0.85F;
        float triBelly = 2.4F + this.windAnim * 0.60F;

        // 3. Tall Mainmast: Sunlit Billowing Square Mainsail & Topsail (crimson-gold diamond heraldry!)
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -46.8F, -16.2F, 20.5F, 21.0F, sqBelly,
                3.0F, 211.0F, 41.0F, 10.0F);
        ShipMeshHelper.renderBillowingSquareSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                -62.8F, -15.3F, 14.5F, 11.0F, sqBelly * 0.80F,
                3.0F, 241.0F, 29.0F, 11.0F);

        // 4. Sunlit Billowing Triangular Bow Jib (strictly 2.6px+ clear ahead of Mainsail max billow -21.2!)
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F, -37.2F, -23.8F,
                0.0F, -15.6F, -38.4F,
                0.0F, -17.4F, -23.8F,
                triBelly);

        // 5. Iconic Sunlit Billowing Triangular Caravel Mizzen Lateen Sail!
        poseStack.pushPose();
        this.mizzenLateen.translateAndRotate(poseStack);
        ShipMeshHelper.renderBillowingTriSail(poseStack, buffer, packedLight, packedOverlay, sailTint,
                0.0F,  0.7F, -14.0F,
                0.0F,  0.7F,  14.0F,
                0.0F, 17.5F,   4.0F,
                triBelly * 1.15F);
        poseStack.popPose();

        // 6. Compact Waving Caravel Guild Pennants
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -73.2F, -13.0F, 12.5F, 2.7F, this.lastAgeInTicks);
        ShipMeshHelper.renderWavingPennant(poseStack, buffer, packedLight, packedOverlay, pennantTint,
                0.0F, -52.8F,  18.2F,  9.0F, 2.1F, this.lastAgeInTicks + 16.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer,
                                int packedLight, int packedOverlay, float r, float g, float b, float a) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
