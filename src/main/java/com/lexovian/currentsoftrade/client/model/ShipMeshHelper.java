package com.lexovian.currentsoftrade.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;

/**
 * High-craft procedural 3D ship hull lofting & sunlit curved billowing sail mesh helper (v1.1.0).
 *
 * <p>Replaces flat shoebox-style rectangular hulls and flat dark-lit cloth planes with:
 * <ul>
 *   <li>Watertight curved cross-section lofted hulls (almond/V-hull/tumblehome flare + crescent sheer)</li>
 *   <li>Hull-hugging curved Copper Hull Plating armor belts with zero Z-fighting</li>
 *   <li>True 3D wind-inflated billowing square, triangular, and trapezoidal gaff sails with upward-biased sunlit normals</li>
 * </ul>
 */
public final class ShipMeshHelper {

    private static final float S = 1.0F / 16.0F;
    private static final float INV_TEX = 1.0F / 512.0F;
    private static final float INV_COPPER = 1.0F / 128.0F;

    private ShipMeshHelper() {}

    /**
     * One transverse hull cross-section station in Minecraft ModelPart pixel coordinates (Y-down, -Z = bow, +Z = stern).
     *
     * @param z          fore-aft coordinate
     * @param yKeel      bottom keel spine Y (positive, e.g. +3.5)
     * @param wChine     half-beam at lower bilge/chine
     * @param yChine     Y at lower bilge/chine (near waterline, e.g. +0.5)
     * @param wBelly     max half-beam at mid-hull belly (waterline/wale)
     * @param yBelly     Y at mid-hull belly (e.g. -3.5)
     * @param wGunwale   half-beam at upper gunwale/rail (can be > wBelly for flare, or < wBelly for Galleon tumblehome!)
     * @param yGunwale   top of outer hull bulwark wall Y (negative = higher!)
     * @param yDeck      walkable interior deck floor Y at this Z station
     */
    public record HullStation(
            float z,
            float yKeel,
            float wChine, float yChine,
            float wBelly, float yBelly,
            float wGunwale, float yGunwale,
            float yDeck
    ) {}

    /**
     * Renders a completely watertight, sculpted, curved wooden ship hull from bow to stern:
     *   - Outer curved hull planking (3 vertical curved bands: keel->chine, chine->belly, belly->gunwale)
     *   - Interior bulwark walls + flat/stepped deck planking + top wooden gunwale cap rail
     *   - Solid curved transom closure at the stern (and sharp stem closure at the bow)
     */
    public static void renderLoftedHull(
            PoseStack poseStack, VertexConsumer buf,
            int packedLight, int packedOverlay,
            HullStation[] st, float wallThick
    ) {
        PoseStack.Pose pose = poseStack.last();
        int n = st.length;
        if (n < 2) return;

        // UV regions on the 512x512 ship texture:
        // Keel/underwater: [4..250, 4..108]
        // Upper hull planks: [260..506, 4..108]
        // Deck planks: [4..250, 116..204]
        // Dark trim/gunwale cap: [388..508, 436..508]
        for (int i = 0; i < n - 1; i++) {
            HullStation a = st[i];
            HullStation b = st[i + 1];
            float t0 = (float) i / (n - 1);
            float t1 = (float) (i + 1) / (n - 1);

            float uKeel0 = Mth.lerp(t0, 6.0F, 248.0F) * INV_TEX;
            float uKeel1 = Mth.lerp(t1, 6.0F, 248.0F) * INV_TEX;
            float uHull0 = Mth.lerp(t0, 262.0F, 504.0F) * INV_TEX;
            float uHull1 = Mth.lerp(t1, 262.0F, 504.0F) * INV_TEX;
            float uDeck0 = Mth.lerp(t0, 6.0F, 248.0F) * INV_TEX;
            float uDeck1 = Mth.lerp(t1, 6.0F, 248.0F) * INV_TEX;
            float uTrim0 = Mth.lerp(t0, 390.0F, 506.0F) * INV_TEX;
            float uTrim1 = Mth.lerp(t1, 390.0F, 506.0F) * INV_TEX;

            // --- PORT (-X) AND STARBOARD (+X) OUTER CURVED HULL STRIPS ---
            for (int side : new int[]{-1, 1}) {
                // 1. Keel bottom -> Chine (wet underwater keel timber)
                emitHullQuad(pose, buf, packedLight, packedOverlay, side,
                        side * 0.4F, a.yKeel, a.z,
                        side * 0.4F, b.yKeel, b.z,
                        side * b.wChine, b.yChine, b.z,
                        side * a.wChine, a.yChine, a.z,
                        uKeel0, 102.0F * INV_TEX, uKeel1, 56.0F * INV_TEX);

                // 2. Chine -> Belly (lower hull planking)
                emitHullQuad(pose, buf, packedLight, packedOverlay, side,
                        side * a.wChine, a.yChine, a.z,
                        side * b.wChine, b.yChine, b.z,
                        side * b.wBelly, b.yBelly, b.z,
                        side * a.wBelly, a.yBelly, a.z,
                        uHull0, 104.0F * INV_TEX, uHull1, 56.0F * INV_TEX);

                // 3. Belly -> Gunwale (upper hull planking — flares out or tumbles inward!)
                emitHullQuad(pose, buf, packedLight, packedOverlay, side,
                        side * a.wBelly, a.yBelly, a.z,
                        side * b.wBelly, b.yBelly, b.z,
                        side * b.wGunwale, b.yGunwale, b.z,
                        side * a.wGunwale, a.yGunwale, a.z,
                        uHull0, 56.0F * INV_TEX, uHull1, 6.0F * INV_TEX);

                // Inner bulwark widths (clamped cleanly >= 0.4)
                float aIn = Math.max(0.35F, a.wGunwale - wallThick);
                float bIn = Math.max(0.35F, b.wGunwale - wallThick);
                float aDeckW = Math.max(0.35F, Math.min(aIn, a.wBelly - wallThick * 0.75F));
                float bDeckW = Math.max(0.35F, Math.min(bIn, b.wBelly - wallThick * 0.75F));

                // 4. Top Gunwale Cap Rail (dark oak trim rim along curved gunwale)
                emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                        side * a.wGunwale, a.yGunwale, a.z,
                        side * b.wGunwale, b.yGunwale, b.z,
                        side * bIn, b.yGunwale, b.z,
                        side * aIn, a.yGunwale, a.z,
                        uTrim0, 440.0F * INV_TEX, uTrim1, 452.0F * INV_TEX,
                        0.0F, -1.0F, 0.0F);

                // 5. Inner Bulwark Wall (gunwale down to deck floor)
                emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                        side * aIn, a.yGunwale, a.z,
                        side * bIn, b.yGunwale, b.z,
                        side * bDeckW, b.yDeck, b.z,
                        side * aDeckW, a.yDeck, a.z,
                        uHull0, 12.0F * INV_TEX, uHull1, 74.0F * INV_TEX,
                        -side * 0.85F, -0.45F, 0.0F);
            }

            // 6. Walkable Tapered Deck Floor (port-inner to starboard-inner)
            float aDeckW = Math.max(0.35F, Math.min(a.wGunwale - wallThick, a.wBelly - wallThick * 0.75F));
            float bDeckW = Math.max(0.35F, Math.min(b.wGunwale - wallThick, b.wBelly - wallThick * 0.75F));
            float vDeckPort = (158.0F - Math.min(40.0F, aDeckW * 3.0F)) * INV_TEX;
            float vDeckStbd = (158.0F + Math.min(40.0F, aDeckW * 3.0F)) * INV_TEX;
            emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                    -aDeckW, a.yDeck, a.z,
                    -bDeckW, b.yDeck, b.z,
                     bDeckW, b.yDeck, b.z,
                     aDeckW, a.yDeck, a.z,
                    uDeck0, vDeckPort, uDeck1, vDeckStbd,
                    0.0F, -1.0F, 0.0F);

            // 7. Flat Keel Bottom Spine Strip (seals underside 100% watertight!)
            emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                    -0.4F, a.yKeel, a.z,
                     0.4F, a.yKeel, a.z,
                     0.4F, b.yKeel, b.z,
                    -0.4F, b.yKeel, b.z,
                    uKeel0, 96.0F * INV_TEX, uKeel1, 106.0F * INV_TEX,
                    0.0F, 1.0F, 0.0F);
        }

        // --- STERN TRANSOM SOLID CLOSURE (last station) ---
        HullStation stern = st[n - 1];
        float uS0 = 270.0F * INV_TEX, uS1 = 440.0F * INV_TEX;
        // Lower transom (keel -> chine)
        emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                -0.4F, stern.yKeel, stern.z,
                 0.4F, stern.yKeel, stern.z,
                 stern.wChine, stern.yChine, stern.z,
                -stern.wChine, stern.yChine, stern.z,
                uS0, 104.0F * INV_TEX, uS1, 76.0F * INV_TEX,
                0.0F, 0.25F, 0.96F);
        // Mid transom (chine -> belly)
        emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                -stern.wChine, stern.yChine, stern.z,
                 stern.wChine, stern.yChine, stern.z,
                 stern.wBelly, stern.yBelly, stern.z,
                -stern.wBelly, stern.yBelly, stern.z,
                uS0, 76.0F * INV_TEX, uS1, 44.0F * INV_TEX,
                0.0F, -0.10F, 0.99F);
        // Upper transom (belly -> gunwale)
        emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                -stern.wBelly, stern.yBelly, stern.z,
                 stern.wBelly, stern.yBelly, stern.z,
                 stern.wGunwale, stern.yGunwale, stern.z,
                -stern.wGunwale, stern.yGunwale, stern.z,
                uS0, 44.0F * INV_TEX, uS1, 8.0F * INV_TEX,
                0.0F, -0.18F, 0.98F);
        // Inner stern bulwark + top stern taffrail cap
        float sternIn = Math.max(0.4F, stern.wGunwale - wallThick);
        emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                -sternIn, stern.yGunwale, stern.z - wallThick,
                 sternIn, stern.yGunwale, stern.z - wallThick,
                 sternIn, stern.yDeck, stern.z - wallThick,
                -sternIn, stern.yDeck, stern.z - wallThick,
                uS0, 14.0F * INV_TEX, uS1, 66.0F * INV_TEX,
                0.0F, -0.25F, -0.96F);
        emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                -stern.wGunwale, stern.yGunwale, stern.z,
                 stern.wGunwale, stern.yGunwale, stern.z,
                 sternIn, stern.yGunwale, stern.z - wallThick,
                -sternIn, stern.yGunwale, stern.z - wallThick,
                390.0F * INV_TEX, 440.0F * INV_TEX, 500.0F * INV_TEX, 452.0F * INV_TEX,
                0.0F, -1.0F, 0.0F);
    }

    /**
     * Renders sleek, curved, zero-overlap Copper Hull Plating hugging the exact sculpted hull waterline!
     */
    public static void renderLoftedCopperArmor(
            PoseStack poseStack, VertexConsumer buf,
            int packedLight, int packedOverlay,
            HullStation[] st
    ) {
        PoseStack.Pose pose = poseStack.last();
        int n = st.length;
        if (n < 2) return;

        float out = 0.28F;
        for (int i = 0; i < n - 1; i++) {
            HullStation a = st[i];
            HullStation b = st[i + 1];
            float u0 = ((i % 2 == 0) ? 0.0F : 32.0F) * INV_COPPER;
            float u1 = u0 + 32.0F * INV_COPPER;

            // Band runs from chine up to belly (smooth curved copper sheathing belt) + slim upper copper trim rail
            for (int side : new int[]{-1, 1}) {
                // Main lower copper sheathing plate
                emitHullQuad(pose, buf, packedLight, packedOverlay, side,
                        side * (a.wChine + out), a.yChine, a.z,
                        side * (b.wChine + out), b.yChine, b.z,
                        side * (b.wBelly + out), b.yBelly, b.z,
                        side * (a.wBelly + out), a.yBelly, a.z,
                        u0, 28.0F * INV_COPPER, u1, 2.0F * INV_COPPER);

                // Slim raised copper trim bead just above belly
                float railOut = out + 0.14F;
                float aRailY = a.yBelly - 0.65F;
                float bRailY = b.yBelly - 0.65F;
                emitHullQuad(pose, buf, packedLight, packedOverlay, side,
                        side * (a.wBelly + railOut), a.yBelly, a.z,
                        side * (b.wBelly + railOut), b.yBelly, b.z,
                        side * (b.wBelly + railOut), bRailY, b.z,
                        side * (a.wBelly + railOut), aRailY, a.z,
                        u0, 74.0F * INV_COPPER, u1, 66.0F * INV_COPPER);
            }
        }

        // Stern copper wings (split cleanly port & starboard around the wooden rudder post!)
        HullStation stern = st[n - 1];
        float sz = stern.z + out;
        float rClr = 1.35F;
        if (stern.wBelly > rClr + 0.5F) {
            for (int side : new int[]{-1, 1}) {
                float xIn = side * rClr;
                float xChOut = side * (stern.wChine + out);
                float xBlOut = side * (stern.wBelly + out);
                emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                        xIn, stern.yChine, sz,
                        xChOut, stern.yChine, sz,
                        xBlOut, stern.yBelly, sz,
                        xIn, stern.yBelly, sz,
                        2.0F * INV_COPPER, 74.0F * INV_COPPER, 30.0F * INV_COPPER, 50.0F * INV_COPPER,
                        0.0F, -0.1F, 1.0F);
            }
        }
    }

    /**
     * Renders a true 3D wind-inflated curved BILLOWING SQUARE SAIL (multi-segment parabolic curve in Z!)
     * mapped onto its exact painted heraldic sail box face on the 512x512 ship texture.
     *
     * @param uFace, vFace  top-left pixel of the front sail face on the 512x512 texture (i.e. u+1, v+1)
     * @param texW, texH    pixel width & height of that painted sail slot
     * @param halfW         half width in model pixels
     * @param height        total vertical drop in model pixels
     * @param bellyZ        forward (-Z) billowing depth in model pixels (e.g. 3.6F..5.2F)
     */
    public static void renderBillowingSquareSail(
            PoseStack poseStack, VertexConsumer buf,
            int packedLight, int packedOverlay, int argbTint,
            float pivotY, float pivotZ,
            float halfW, float height, float bellyZ,
            float uFace, float vFace, float texW, float texH
    ) {
        PoseStack.Pose pose = poseStack.last();
        int cols = 6;
        int rows = 4;

        for (int r = 0; r < rows; r++) {
            float vt0 = (float) r / rows;
            float vt1 = (float) (r + 1) / rows;
            float y0 = pivotY + vt0 * height;
            float y1 = pivotY + vt1 * height;
            float v0 = (vFace + vt0 * texH) * INV_TEX;
            float v1 = (vFace + vt1 * texH) * INV_TEX;
            float vCurve0 = Mth.sin(vt0 * Mth.PI);
            float vCurve1 = Mth.sin(vt1 * Mth.PI);
            // Slight graceful trapezoidal flare toward the bottom foot of the sail
            float wScale0 = 1.0F + vt0 * 0.06F;
            float wScale1 = 1.0F + vt1 * 0.06F;

            for (int c = 0; c < cols; c++) {
                float ut0 = (float) c / cols;
                float ut1 = (float) (c + 1) / cols;
                float x00 = Mth.lerp(ut0, -halfW * wScale0, halfW * wScale0);
                float x10 = Mth.lerp(ut1, -halfW * wScale0, halfW * wScale0);
                float x01 = Mth.lerp(ut0, -halfW * wScale1, halfW * wScale1);
                float x11 = Mth.lerp(ut1, -halfW * wScale1, halfW * wScale1);

                float hCurve0 = 0.35F + 0.65F * Mth.sin(ut0 * Mth.PI);
                float hCurve1 = 0.35F + 0.65F * Mth.sin(ut1 * Mth.PI);

                float z00 = pivotZ - bellyZ * vCurve0 * hCurve0;
                float z10 = pivotZ - bellyZ * vCurve0 * hCurve1;
                float z01 = pivotZ - bellyZ * vCurve1 * hCurve0;
                float z11 = pivotZ - bellyZ * vCurve1 * hCurve1;

                float u0 = (uFace + ut0 * texW) * INV_TEX;
                float u1 = (uFace + ut1 * texW) * INV_TEX;

                // Upward-biased sunlit cloth normal (catches bright sunlight + gentle belly curve shading!)
                float slopeZ = (vt0 + vt1 < 1.0F) ? -0.42F : 0.25F;
                float nLen = Mth.sqrt(slopeZ * slopeZ + 0.85F * 0.85F);
                float ny = -0.85F / nLen;
                float nz = slopeZ / nLen;

                // Double-sided (entityCutoutNoCull renders both sides cleanly with bright sunlit normal!)
                emitClothQuad(pose, buf, packedLight, packedOverlay, argbTint,
                        x00, y0, z00,
                        x10, y0, z10,
                        x11, y1, z11,
                        x01, y1, z01,
                        u0, v0, u1, v1,
                        0.0F, ny, nz);
            }
        }
    }

    /**
     * Renders a sunlit, wind-curved 3D BILLOWING TRIANGULAR SAIL (Jibs, Staysails, Gaff Topsails, Lateens).
     * Never dark grey — uses upward-biased sunlit cloth normals and smooth 3x3 wind-bellied subdivisions!
     */
    public static void renderBillowingTriSail(
            PoseStack poseStack, VertexConsumer buf,
            int packedLight, int packedOverlay, int argbTint,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float bellyX
    ) {
        PoseStack.Pose pose = poseStack.last();
        // Pure stitched sailcloth region [264..316, 232..298]
        float u0 = 264.0F * INV_TEX, u1 = 316.0F * INV_TEX;
        float v0 = 232.0F * INV_TEX, v1 = 298.0F * INV_TEX;

        int steps = 3;
        // Subdivide triangle in barycentric strips from A (top) down to base BC
        for (int r = 0; r < steps; r++) {
            float t0 = (float) r / steps;
            float t1 = (float) (r + 1) / steps;
            // Left edge A->B, Right edge A->C
            float l0x = Mth.lerp(t0, ax, bx), l0y = Mth.lerp(t0, ay, by), l0z = Mth.lerp(t0, az, bz);
            float r0x = Mth.lerp(t0, ax, cx), r0y = Mth.lerp(t0, ay, cy), r0z = Mth.lerp(t0, az, cz);
            float l1x = Mth.lerp(t1, ax, bx), l1y = Mth.lerp(t1, ay, by), l1z = Mth.lerp(t1, az, bz);
            float r1x = Mth.lerp(t1, ax, cx), r1y = Mth.lerp(t1, ay, cy), r1z = Mth.lerp(t1, az, cz);

            float bRow0 = Mth.sin(t0 * Mth.PI) * bellyX;
            float bRow1 = Mth.sin(t1 * Mth.PI) * bellyX;

            for (int c = 0; c < steps; c++) {
                float s0 = (float) c / steps;
                float s1 = (float) (c + 1) / steps;

                float bulge00 = bRow0 * Mth.sin(s0 * Mth.PI);
                float bulge10 = bRow0 * Mth.sin(s1 * Mth.PI);
                float bulge01 = bRow1 * Mth.sin(s0 * Mth.PI);
                float bulge11 = bRow1 * Mth.sin(s1 * Mth.PI);

                float x00 = Mth.lerp(s0, l0x, r0x) + bulge00;
                float y00 = Mth.lerp(s0, l0y, r0y);
                float z00 = Mth.lerp(s0, l0z, r0z);

                float x10 = Mth.lerp(s1, l0x, r0x) + bulge10;
                float y10 = Mth.lerp(s1, l0y, r0y);
                float z10 = Mth.lerp(s1, l0z, r0z);

                float x01 = Mth.lerp(s0, l1x, r1x) + bulge01;
                float y01 = Mth.lerp(s0, l1y, r1y);
                float z01 = Mth.lerp(s0, l1z, r1z);

                float x11 = Mth.lerp(s1, l1x, r1x) + bulge11;
                float y11 = Mth.lerp(s1, l1y, r1y);
                float z11 = Mth.lerp(s1, l1z, r1z);

                float uu0 = Mth.lerp(s0, u0, u1);
                float uu1 = Mth.lerp(s1, u0, u1);
                float vv0 = Mth.lerp(t0, v0, v1);
                float vv1 = Mth.lerp(t1, v0, v1);

                // Sunlit upward-biased cloth normal (bright cream-white, gentle fold contrast!)
                float nx = (s0 + s1 < 1.0F) ? -0.32F : 0.32F;
                emitClothQuad(pose, buf, packedLight, packedOverlay, argbTint,
                        x00, y00, z00,
                        x10, y10, z10,
                        x11, y11, z11,
                        x01, y01, z01,
                        uu0, vv0, uu1, vv1,
                        nx, -0.92F, 0.22F);
            }
        }
    }

    /**
     * Renders a sunlit, wind-inflated 3D BILLOWING QUADRILATERAL / TRAPEZOIDAL FORE-AND-AFT SAIL
     * (Brigantine Gaff Mainsail & Galleon Royal Gaff Spanker) with smooth 4x3 wind curvature and sunlit normals!
     */
    public static void renderBillowingQuadSail(
            PoseStack poseStack, VertexConsumer buf,
            int packedLight, int packedOverlay, int argbTint,
            float ax, float ay, float az,
            float bx, float by, float bz,
            float cx, float cy, float cz,
            float dx, float dy, float dz,
            float bellyX
    ) {
        PoseStack.Pose pose = poseStack.last();
        float u0 = 264.0F * INV_TEX, u1 = 316.0F * INV_TEX;
        float v0 = 232.0F * INV_TEX, v1 = 298.0F * INV_TEX;

        int cols = 4;
        int rows = 3;
        for (int r = 0; r < rows; r++) {
            float t0 = (float) r / rows;
            float t1 = (float) (r + 1) / rows;
            float f0x = Mth.lerp(t0, ax, dx), f0y = Mth.lerp(t0, ay, dy), f0z = Mth.lerp(t0, az, dz);
            float a0x = Mth.lerp(t0, bx, cx), a0y = Mth.lerp(t0, by, cy), a0z = Mth.lerp(t0, bz, cz);
            float f1x = Mth.lerp(t1, ax, dx), f1y = Mth.lerp(t1, ay, dy), f1z = Mth.lerp(t1, az, dz);
            float a1x = Mth.lerp(t1, bx, cx), a1y = Mth.lerp(t1, by, cy), a1z = Mth.lerp(t1, bz, cz);

            float vBelly0 = 0.28F + 0.72F * Mth.sin(t0 * Mth.PI);
            float vBelly1 = 0.28F + 0.72F * Mth.sin(t1 * Mth.PI);

            for (int c = 0; c < cols; c++) {
                float s0 = (float) c / cols;
                float s1 = (float) (c + 1) / cols;

                float b00 = bellyX * vBelly0 * Mth.sin(s0 * Mth.PI);
                float b10 = bellyX * vBelly0 * Mth.sin(s1 * Mth.PI);
                float b01 = bellyX * vBelly1 * Mth.sin(s0 * Mth.PI);
                float b11 = bellyX * vBelly1 * Mth.sin(s1 * Mth.PI);

                float x00 = Mth.lerp(s0, f0x, a0x) + b00;
                float y00 = Mth.lerp(s0, f0y, a0y);
                float z00 = Mth.lerp(s0, f0z, a0z);

                float x10 = Mth.lerp(s1, f0x, a0x) + b10;
                float y10 = Mth.lerp(s1, f0y, a0y);
                float z10 = Mth.lerp(s1, f0z, a0z);

                float x01 = Mth.lerp(s0, f1x, a1x) + b01;
                float y01 = Mth.lerp(s0, f1y, a1y);
                float z01 = Mth.lerp(s0, f1z, a1z);

                float x11 = Mth.lerp(s1, f1x, a1x) + b11;
                float y11 = Mth.lerp(s1, f1y, a1y);
                float z11 = Mth.lerp(s1, f1z, a1z);

                float uu0 = Mth.lerp(s0, u0, u1);
                float uu1 = Mth.lerp(s1, u0, u1);
                float vv0 = Mth.lerp(t0, v0, v1);
                float vv1 = Mth.lerp(t1, v0, v1);

                float nx = (s0 + s1 < 1.0F) ? -0.30F : 0.30F;
                emitClothQuad(pose, buf, packedLight, packedOverlay, argbTint,
                        x00, y00, z00,
                        x10, y10, z10,
                        x11, y11, z11,
                        x01, y01, z01,
                        uu0, vv0, uu1, vv1,
                        nx, -0.92F, 0.24F);
            }
        }
    }

    /**
     * Renders a graceful, waving, tapered swallowtail ship pennant (compact, animated cloth — never a stiff stick!).
     */
    public static void renderWavingPennant(
            PoseStack poseStack, VertexConsumer buf,
            int packedLight, int packedOverlay, int argbTint,
            float ox, float oy, float oz,
            float length, float baseHeight, float ageInTicks
    ) {
        PoseStack.Pose pose = poseStack.last();
        // Solid accent stripe band [264..372, 310..330] for vibrant heraldic pennant color!
        float u0 = 264.0F * INV_TEX, u1 = 372.0F * INV_TEX;
        float v0 = 310.0F * INV_TEX, v1 = 330.0F * INV_TEX;
        int segs = 4;
        for (int i = 0; i < segs; i++) {
            float t0 = (float) i / segs;
            float t1 = (float) (i + 1) / segs;
            // Streams aft (+Z) and slightly windward (+X) with realistic sinusoidal flutter!
            float z0 = oz + t0 * length;
            float z1 = oz + t1 * length;
            float x0 = ox + t0 * (length * 0.20F) + Mth.sin(ageInTicks * 0.24F - t0 * 4.2F) * (t0 * 1.4F);
            float x1 = ox + t1 * (length * 0.20F) + Mth.sin(ageInTicks * 0.24F - t1 * 4.2F) * (t1 * 1.4F);
            float h0 = baseHeight * (1.0F - t0 * 0.72F);
            float h1 = baseHeight * (1.0F - t1 * 0.72F);
            float yTop0 = oy - h0 * 0.5F + t0 * 0.6F;
            float yTop1 = oy - h1 * 0.5F + t1 * 0.6F;
            float yBot0 = yTop0 + h0;
            float yBot1 = yTop1 + h1;
            float uu0 = Mth.lerp(t0, u0, u1);
            float uu1 = Mth.lerp(t1, u0, u1);
            emitClothQuad(pose, buf, packedLight, packedOverlay, argbTint,
                    x0, yTop0, z0,
                    x1, yTop1, z1,
                    x1, yBot1, z1,
                    x0, yBot0, z0,
                    uu0, v0, uu1, v1,
                    0.25F, -0.94F, 0.22F);
        }
    }

    private static void emitHullQuad(
            PoseStack.Pose pose, VertexConsumer buf,
            int packedLight, int packedOverlay, int side,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1
    ) {
        // Compute genuine outward normal of the curved hull facet so Minecraft lights curved bows & tumblehome!
        float ux = x1 - x0, uy = y1 - y0, uz = z1 - z0;
        float vx = x3 - x0, vy = y3 - y0, vz = z3 - z0;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        // Orient outward toward `side` (+X or -X)
        if (nx * side < 0.0F) {
            nx = -nx; ny = -ny; nz = -nz;
        }
        // Subtle upward bias so curved planking reads warm and crisp without black side shadows
        ny -= 0.28F;
        float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1.0E-4F) { nx /= len; ny /= len; nz /= len; } else { nx = side; ny = -0.25F; nz = 0.0F; }
        emitOrientedQuad(pose, buf, packedLight, packedOverlay,
                x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                u0, v0, u1, v1, nx, ny, nz);
    }

    private static void emitOrientedQuad(
            PoseStack.Pose pose, VertexConsumer buf,
            int packedLight, int packedOverlay,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz
    ) {
        emitClothQuad(pose, buf, packedLight, packedOverlay, 0xFFFFFFFF,
                x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3,
                u0, v0, u1, v1, nx, ny, nz);
    }

    private static void emitClothQuad(
            PoseStack.Pose pose, VertexConsumer buf,
            int packedLight, int packedOverlay, int argbTint,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float nx, float ny, float nz
    ) {
        int cr = (argbTint >> 16) & 0xFF, cg = (argbTint >> 8) & 0xFF, cb = argbTint & 0xFF, ca = (argbTint >>> 24) & 0xFF;
        org.joml.Matrix4f mat = pose.pose();
        org.joml.Matrix3f norm = pose.normal();
        buf.vertex(mat, x0 * S, y0 * S, z0 * S).color(cr, cg, cb, ca).uv(u0, v0).overlayCoords(packedOverlay).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
        buf.vertex(mat, x1 * S, y1 * S, z1 * S).color(cr, cg, cb, ca).uv(u1, v0).overlayCoords(packedOverlay).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
        buf.vertex(mat, x2 * S, y2 * S, z2 * S).color(cr, cg, cb, ca).uv(u1, v1).overlayCoords(packedOverlay).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
        buf.vertex(mat, x3 * S, y3 * S, z3 * S).color(cr, cg, cb, ca).uv(u0, v1).overlayCoords(packedOverlay).uv2(packedLight).normal(norm, nx, ny, nz).endVertex();
    }
}
