package com.lexovian.currentsoftrade.client.renderer;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public class SloopRenderState extends EntityRenderState {
    public Identifier texture;
    public float yRot;
    public float hurtTime;
    public float damage;
    public int hurtDir;
    public float ageInTicks;
    public float roll;
    public float pitch;
    public float windAnim;
    public float tradePennantYRot;
    public float tradePennantZRot;
    public float helmWheelZRot;
    public float bannerPhase;

    public int modelKind = 0; // 0=Sloop, 1=Trade, 2=Cargo, 3=Brig, 4=Galleon
    public boolean isCorsair;
    public boolean hasCopperHull;
    public boolean hasBowLantern;
    public boolean hasBanner;
    public boolean hasSwivelHarpoon;
    public float swivelHarpoonYRot;
    public boolean hasTrawlNet;
    public float trawlNetXRot;
    public int figureheadType = 0;

    public int sailColorId = -1;
    public int bowLantern = 0;
    public int pennantColorId = -1;
    public ItemStack bannerStack = ItemStack.EMPTY;

    public boolean hasMooringLead = false;
    public double mooringStartX, mooringStartY, mooringStartZ;
    public float mooringDx, mooringDy, mooringDz;
    public int mooringShipBL, mooringBollardBL, mooringShipSL, mooringBollardSL;
}
