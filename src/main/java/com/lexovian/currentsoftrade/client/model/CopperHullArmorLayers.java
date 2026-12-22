package com.lexovian.currentsoftrade.client.model;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Clean, strictly non-overlapping 3D Copper Hull Plating for all 5 vessels
 * (Sloop, Trade Ship, Cargo Ship, Brig, and Galleon).
 *
 * <p>Every armor box is strictly disjoint (zero coplanar/overlapping faces, zero Z-fighting)
 * and sized to fit cleanly inside the smooth 128x128 Cut-Copper hull sheathing texture.
 */
public final class CopperHullArmorLayers {

    private CopperHullArmorLayers() {}

    private static LayerDefinition buildArmorLayer(
            float halfBeam,
            float armorTopY,
            float armorHeight,
            float midStartZ,
            float sternZ,
            float[][] prowSteps,
            float noseHalfW,
            float noseZ
    ) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder cb = CubeListBuilder.create();

        // Thin proud sheathing (0.28F outside wooden hull) + sleek upper copper rail strictly ABOVE it (zero Y overlap!)
        float thick = 0.28F;
        float railH = 0.55F;
        float railThick = 0.36F;
        float railY = armorTopY - railH;

        float sideLen = sternZ - midStartZ;
        int segments = Math.max(3, Math.round(sideLen / 14.0F));
        float segLen = sideLen / segments;

        // 1. Flush, non-overlapping Port & Starboard Waterline Copper Plates + Upper Copper Trim Rail
        for (int i = 0; i < segments; i++) {
            float z0 = midStartZ + i * segLen;
            int uOff = (i % 2 == 0) ? 0 : 32;
            // Lower waterline armor belt
            cb.texOffs(uOff, 0).addBox(-halfBeam - thick, armorTopY, z0, thick, armorHeight, segLen);
            cb.texOffs(uOff, 32).addBox(halfBeam, armorTopY, z0, thick, armorHeight, segLen);
            // Upper trim rail (strictly above armorTopY -> zero overlap with lower plate!)
            cb.texOffs(uOff, 64).addBox(-halfBeam - railThick, railY, z0, railThick, railH, segLen);
            cb.texOffs(uOff, 80).addBox(halfBeam, railY, z0, railThick, railH, segLen);
        }

        // 2. Stepped Tapered Prow Sheathing (exact side plates only — strictly disjoint from midship & wooden steps!)
        for (int i = 0; i < prowSteps.length; i++) {
            float pw = prowSteps[i][0];
            float pz = prowSteps[i][1];
            float plen = prowSteps[i][2];
            int uOff = (i % 2 == 0) ? 0 : 32;
            cb.texOffs(uOff, 0).addBox(-pw - thick, armorTopY, pz, thick, armorHeight, plen);
            cb.texOffs(uOff, 32).addBox(pw, armorTopY, pz, thick, armorHeight, plen);
            cb.texOffs(uOff, 64).addBox(-pw - railThick, railY, pz, railThick, railH, plen);
            cb.texOffs(uOff, 80).addBox(pw, railY, pz, railThick, railH, plen);
        }

        // 3. Front Bow Nose Plate (strictly in front of nose_closure, width matches wooden nose — zero overlap!)
        cb.texOffs(0, 96).addBox(-noseHalfW, armorTopY, noseZ - thick, noseHalfW * 2.0F, armorHeight, thick);
        cb.texOffs(32, 96).addBox(-noseHalfW, railY, noseZ - railThick, noseHalfW * 2.0F, railH, railThick);

        // 4. Stern Transom Band (split cleanly port & starboard around the center wooden rudder post — ZERO Z-fighting!)
        float rudderClear = 1.25F;
        float sternWingW = Math.max(1.0F, halfBeam - rudderClear);
        cb.texOffs(0, 48).addBox(-halfBeam, armorTopY, sternZ, sternWingW, armorHeight, thick);
        cb.texOffs(32, 48).addBox(rudderClear, armorTopY, sternZ, sternWingW, armorHeight, thick);
        cb.texOffs(0, 80).addBox(-halfBeam, railY, sternZ, sternWingW, railH, railThick);
        cb.texOffs(32, 80).addBox(rudderClear, railY, sternZ, sternWingW, railH, railThick);

        root.addOrReplaceChild("copper_armor", cb, PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 128);
    }

    public static LayerDefinition createSloopLayer() {
        return buildArmorLayer(
                8.6F, -3.8F, 4.0F, -15.0F, 18.4F,
                new float[][]{
                        {8.2F, -18.0F, 3.0F},
                        {6.6F, -20.8F, 2.8F},
                        {4.6F, -22.8F, 2.0F}
                },
                2.6F, -23.6F
        );
    }

    public static LayerDefinition createTradeBoatLayer() {
        return buildArmorLayer(
                9.4F, -4.2F, 4.4F, -22.2F, 22.8F,
                new float[][]{
                        {7.8F, -24.6F, 2.4F},
                        {6.2F, -26.4F, 1.8F},
                        {4.6F, -27.6F, 1.2F}
                },
                2.6F, -28.6F
        );
    }

    public static LayerDefinition createBrigLayer() {
        return buildArmorLayer(
                9.2F, -4.2F, 4.4F, -22.2F, 22.8F,
                new float[][]{
                        {7.6F, -24.8F, 2.6F},
                        {6.0F, -26.8F, 2.0F},
                        {4.6F, -28.2F, 1.4F}
                },
                2.8F, -29.2F
        );
    }

    public static LayerDefinition createCargoBoatLayer() {
        return buildArmorLayer(
                10.8F, -2.85F, 3.25F, -24.5F, 24.8F,
                new float[][]{
                        {9.2F, -27.0F, 2.5F},
                        {7.4F, -29.0F, 2.0F},
                        {5.8F, -30.4F, 1.4F}
                },
                3.6F, -31.4F
        );
    }

    public static LayerDefinition createGalleonLayer() {
        return buildArmorLayer(
                11.4F, -4.6F, 5.0F, -25.4F, 26.4F,
                new float[][]{
                        {9.6F, -27.8F, 2.4F},
                        {7.8F, -29.8F, 2.0F},
                        {6.0F, -31.4F, 1.6F}
                },
                3.8F, -32.4F
        );
    }
}
