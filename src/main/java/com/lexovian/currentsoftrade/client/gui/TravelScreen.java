package com.lexovian.currentsoftrade.client.gui;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.item.NauticalChartItem;
import com.lexovian.currentsoftrade.network.ModPayloads;
import com.lexovian.currentsoftrade.world.inventory.TravelMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public class TravelScreen extends AbstractContainerScreen<TravelMenu> {

    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "textures/gui/travel_gui.png");

    private Button travelButton;
    private Button backButton;
    private Button sloopBtn;
    private Button brigBtn;
    private Button galleonBtn;
    private int selectedShipClass = 0; // 0=Sloop (3), 1=Brig (5), 2=Galleon (7)

    public TravelScreen(TravelMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 196, 212);
        this.titleLabelX = 48;
        this.titleLabelY = 9;
        this.inventoryLabelX = 18;
        this.inventoryLabelY = 112;
    }

    @Override
    protected void init() {
        super.init();

        // Compact Back button placed cleanly at the top-left, ending at y=21
        this.backButton = Button.builder(Component.translatable("gui.currents_of_trade.back"), b -> {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new ModPayloads.OpenAnchorPointPayload(this.menu.getCurrentPos()));
        }).bounds(this.leftPos + 7, this.topPos + 6, 36, 15).build();

        // Vessel selector tabs: Sloop (3 seats), Brig (5 seats, fastest), Galleon (7 seats)
        int tabY = this.topPos + 77;
        this.sloopBtn = Button.builder(
                Component.translatable("entity.currents_of_trade.sloop").append(Component.literal(" (3)")),
                b -> selectShip(0)
        ).bounds(this.leftPos + 11, tabY, 56, 15).build();
        this.brigBtn = Button.builder(
                Component.translatable("entity.currents_of_trade.brig").append(Component.literal(" (5)")),
                b -> selectShip(1)
        ).bounds(this.leftPos + 70, tabY, 56, 15).build();
        this.galleonBtn = Button.builder(
                Component.translatable("entity.currents_of_trade.galleon").append(Component.literal(" (7)")),
                b -> selectShip(2)
        ).bounds(this.leftPos + 129, tabY, 56, 15).build();

        int travelBtnWidth = 128;
        int travelBtnHeight = 15;
        int travelBtnX = this.leftPos + (this.imageWidth - travelBtnWidth) / 2;

        this.travelButton = Button.builder(Component.translatable("gui.currents_of_trade.travel_btn"), b -> {
            net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new ModPayloads.ExecuteTravelPayload(this.menu.getCurrentPos(), this.selectedShipClass));
        }).bounds(travelBtnX, this.topPos + 94, travelBtnWidth, travelBtnHeight).build();

        this.addRenderableWidget(this.backButton);
        this.addRenderableWidget(this.sloopBtn);
        this.addRenderableWidget(this.brigBtn);
        this.addRenderableWidget(this.galleonBtn);
        this.addRenderableWidget(this.travelButton);
        updateShipTabs();
    }

    private void selectShip(int cls) {
        this.selectedShipClass = cls;
        updateShipTabs();
    }

    private void updateShipTabs() {
        if (this.sloopBtn != null) this.sloopBtn.active = (this.selectedShipClass != 0);
        if (this.brigBtn != null) this.brigBtn.active = (this.selectedShipClass != 1);
        if (this.galleonBtn != null) this.galleonBtn.active = (this.selectedShipClass != 2);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.travelButton != null) {
            this.travelButton.active = this.menu.canTravel(this.selectedShipClass);
            AnchorPointBlockEntity.HarborStatus status = this.menu.getHarborStatus();
            if (status != AnchorPointBlockEntity.HarborStatus.VALID) {
                this.travelButton.setMessage(Component.translatable("gui.currents_of_trade.btn_invalid_harbor"));
            } else if (this.menu.getCooldownSeconds() > 0) {
                this.travelButton.setMessage(Component.translatable("gui.currents_of_trade.btn_cooldown", this.menu.getCooldownSeconds()));
            } else if (this.menu.isTooExpensive(this.selectedShipClass)) {
                this.travelButton.setMessage(Component.translatable("gui.currents_of_trade.btn_too_expensive"));
            } else {
                this.travelButton.setMessage(Component.translatable("gui.currents_of_trade.travel_btn"));
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick);
        guiGraphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY) {
        // Draw Titles
        guiGraphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 4210752, false);
        guiGraphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 4210752, false);

        // Slot headers centered over Slot 0 (x=43..59 -> center 51) and Slot 1 (x=137..153 -> center 145)
        Component chartLabel = Component.translatable("gui.currents_of_trade.slot_chart");
        Component feeLabel = Component.translatable("gui.currents_of_trade.slot_fee");
        guiGraphics.text(this.font, chartLabel, 51 - this.font.width(chartLabel) / 2, 24, 0x404040, false);
        guiGraphics.text(this.font, feeLabel, 145 - this.font.width(feeLabel) / 2, 24, 0x404040, false);

        // Arrow between slots at y=40
        guiGraphics.text(this.font, "\u2794", 94, 40, 0x666666, false);

        // Destination & fee text in middle area
        AnchorPointBlockEntity.HarborStatus status = this.menu.getHarborStatus();
        if (status != AnchorPointBlockEntity.HarborStatus.VALID) {
            Component warnText;
            Component warnSub;
            switch (status) {
                case TOO_SMALL -> {
                    warnText = Component.translatable("gui.currents_of_trade.harbor_too_small");
                    warnSub = Component.translatable("gui.currents_of_trade.harbor_too_small_sub");
                }
                case UNDERGROUND -> {
                    warnText = Component.translatable("gui.currents_of_trade.harbor_underground");
                    warnSub = Component.translatable("gui.currents_of_trade.harbor_underground_sub");
                }
                case TOO_SHALLOW -> {
                    warnText = Component.translatable("gui.currents_of_trade.harbor_too_shallow");
                    warnSub = Component.translatable("gui.currents_of_trade.harbor_too_shallow_sub");
                }
                case WRONG_DIMENSION -> {
                    warnText = Component.translatable("gui.currents_of_trade.harbor_wrong_dim");
                    warnSub = Component.translatable("gui.currents_of_trade.harbor_wrong_dim_sub");
                }
                default -> {
                    warnText = Component.translatable("gui.currents_of_trade.near_water_required");
                    warnSub = Component.translatable("gui.currents_of_trade.near_water_sub");
                }
            }
            int warnX = (this.imageWidth - this.font.width(warnText)) / 2;
            int subX = (this.imageWidth - this.font.width(warnSub)) / 2;
            guiGraphics.text(this.font, warnText, warnX, 55, 0xC0392B, false);
            guiGraphics.text(this.font, warnSub, subX, 66, 0x777777, false);
        } else if (this.menu.getCooldownSeconds() > 0) {
            Component cdText = Component.translatable("gui.currents_of_trade.cooldown_active", this.menu.getCooldownSeconds());
            Component cdSub = Component.translatable("gui.currents_of_trade.cooldown_sub");
            int cdX = (this.imageWidth - this.font.width(cdText)) / 2;
            int subX = (this.imageWidth - this.font.width(cdSub)) / 2;
            guiGraphics.text(this.font, cdText, cdX, 55, 0xD97706, false);
            guiGraphics.text(this.font, cdSub, subX, 66, 0x777777, false);
        } else {
            ItemStack chart = this.menu.getChartStack();
            String harborName = NauticalChartItem.getHarborName(chart);

            if (harborName != null) {
                int distance = this.menu.getDistance();
                int req = this.menu.getRequiredDoubloons(this.selectedShipClass);

                Component destText = Component.translatable("gui.currents_of_trade.dest_label", harborName);
                int destX = (this.imageWidth - this.font.width(destText)) / 2;
                guiGraphics.text(this.font, destText, destX, 55, 0x1B4D3E, false);

                if (this.menu.isTooExpensive(this.selectedShipClass)) {
                    Component expensiveText = Component.translatable("gui.currents_of_trade.too_expensive_full", distance, TravelMenu.getMaxDoubloons());
                    int expX = (this.imageWidth - this.font.width(expensiveText)) / 2;
                    guiGraphics.text(this.font, expensiveText, expX, 66, 0xC0392B, false);
                } else {
                    Component feeText = Component.translatable("gui.currents_of_trade.fee_label", distance, req);
                    int feeX = (this.imageWidth - this.font.width(feeText)) / 2;
                    guiGraphics.text(this.font, feeText, feeX, 66, 0x8B5A00, false);
                }
            } else {
                Component promptText = Component.translatable("gui.currents_of_trade.insert_chart");
                int promptX = (this.imageWidth - this.font.width(promptText)) / 2;
                guiGraphics.text(this.font, promptText, promptX, 60, 0x777777, false);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick);
        
    }
}
