package com.lexovian.currentsoftrade.client.gui;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.item.RouteJournalItem;
import com.lexovian.currentsoftrade.network.ModPayloads;
import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import com.lexovian.currentsoftrade.world.harbor.HarborTradeOffer;
import com.lexovian.currentsoftrade.world.market.MaritimeMarketEvent;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;


/**
 * Interactive 4-Tab Nautical Atlas & Maritime Compendium Screen
 * opened by either the Route Journal or the Captain's Chart Table block.
 */
public class NauticalAtlasScreen extends Screen {

    private static final int GUI_WIDTH = 348;
    private static final int GUI_HEIGHT = 236;

    @Nullable
    private final InteractionHand hand;
    private int leftPos;
    private int topPos;
    private int currentTab;

    private Button tabMapBtn;
    private Button tabArbitrageBtn;
    private Button tabGuideBtn;
    private Button tabUpgradesBtn;

    public NauticalAtlasScreen(@Nullable InteractionHand hand) {
        this(hand, 0);
    }

    public NauticalAtlasScreen(@Nullable InteractionHand hand, int initialTab) {
        super(Component.translatable("gui.currents_of_trade.atlas.title"));
        this.hand = hand;
        this.currentTab = Mth.clamp(initialTab, 0, 3);
    }

    public static void open(InteractionHand hand) {
        Minecraft.getInstance().setScreen(new NauticalAtlasScreen(hand, 0));
    }

    public static void openFromTable() {
        Minecraft mc = Minecraft.getInstance();
        InteractionHand foundHand = null;
        boolean hasAnyJournal = false;
        if (mc.player != null) {
            if (mc.player.getMainHandItem().getItem() instanceof RouteJournalItem) {
                foundHand = InteractionHand.MAIN_HAND;
                hasAnyJournal = true;
            } else if (mc.player.getOffhandItem().getItem() instanceof RouteJournalItem) {
                foundHand = InteractionHand.OFF_HAND;
                hasAnyJournal = true;
            } else {
                for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                    if (mc.player.getInventory().getItem(i).getItem() instanceof RouteJournalItem) {
                        hasAnyJournal = true;
                        break;
                    }
                }
            }
        }
        mc.setScreen(new NauticalAtlasScreen(foundHand, hasAnyJournal ? 0 : 1));
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - GUI_WIDTH) / 2;
        this.topPos = (this.height - GUI_HEIGHT) / 2;

        int tabW = 80;
        int tabY = this.topPos + 22;
        this.tabMapBtn = Button.builder(Component.translatable("gui.currents_of_trade.atlas.tab_map"), b -> switchTab(0))
                .bounds(this.leftPos + 10, tabY, tabW, 18).build();
        this.tabArbitrageBtn = Button.builder(Component.translatable("gui.currents_of_trade.atlas.tab_arbitrage"), b -> switchTab(1))
                .bounds(this.leftPos + 93, tabY, tabW, 18).build();
        this.tabGuideBtn = Button.builder(Component.translatable("gui.currents_of_trade.atlas.tab_guild"), b -> switchTab(2))
                .bounds(this.leftPos + 176, tabY, tabW, 18).build();
        this.tabUpgradesBtn = Button.builder(Component.translatable("gui.currents_of_trade.atlas.tab_upgrades"), b -> switchTab(3))
                .bounds(this.leftPos + 259, tabY, tabW, 18).build();

        this.addRenderableWidget(this.tabMapBtn);
        this.addRenderableWidget(this.tabArbitrageBtn);
        this.addRenderableWidget(this.tabGuideBtn);
        this.addRenderableWidget(this.tabUpgradesBtn);
        updateTabButtons();
    }

    private void switchTab(int tab) {
        this.currentTab = tab;
        updateTabButtons();
        if (this.minecraft != null && this.minecraft.player != null) {
            this.minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.8F, 1.1F);
        }
    }

    private void updateTabButtons() {
        if (this.tabMapBtn != null) this.tabMapBtn.active = (this.currentTab != 0);
        if (this.tabArbitrageBtn != null) this.tabArbitrageBtn.active = (this.currentTab != 1);
        if (this.tabGuideBtn != null) this.tabGuideBtn.active = (this.currentTab != 2);
        if (this.tabUpgradesBtn != null) this.tabUpgradesBtn.active = (this.currentTab != 3);
    }

    private ItemStack getJournalStack() {
        if (this.minecraft == null || this.minecraft.player == null) return ItemStack.EMPTY;
        if (this.hand != null) {
            ItemStack stack = this.minecraft.player.getItemInHand(this.hand);
            if (stack.getItem() instanceof RouteJournalItem) return stack;
        }
        if (this.minecraft.player.getMainHandItem().getItem() instanceof RouteJournalItem) {
            return this.minecraft.player.getMainHandItem();
        }
        if (this.minecraft.player.getOffhandItem().getItem() instanceof RouteJournalItem) {
            return this.minecraft.player.getOffhandItem();
        }
        for (int i = 0; i < this.minecraft.player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = this.minecraft.player.getInventory().getItem(i);
            if (invStack.getItem() instanceof RouteJournalItem) return invStack;
        }
        return ItemStack.EMPTY;
    }

    @Nullable
    private InteractionHand resolveEditableHand() {
        if (this.minecraft == null || this.minecraft.player == null) return null;
        if (this.hand != null && this.minecraft.player.getItemInHand(this.hand).getItem() instanceof RouteJournalItem) {
            return this.hand;
        }
        if (this.minecraft.player.getMainHandItem().getItem() instanceof RouteJournalItem) {
            return InteractionHand.MAIN_HAND;
        }
        if (this.minecraft.player.getOffhandItem().getItem() instanceof RouteJournalItem) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(this.leftPos - 2, this.topPos - 2, this.leftPos + GUI_WIDTH + 2, this.topPos + GUI_HEIGHT + 2, 0xFF1A2634);
        g.fill(this.leftPos, this.topPos, this.leftPos + GUI_WIDTH, this.topPos + GUI_HEIGHT, 0xFFF2E6CE);
        g.outline(this.leftPos + 3, this.topPos + 3, GUI_WIDTH - 6, GUI_HEIGHT - 6, 0xFF8B6914);

        g.fill(this.leftPos + 4, this.topPos + 4, this.leftPos + GUI_WIDTH - 4, this.topPos + 20, 0xFF1B2D3E);
        g.centeredText(this.font, this.title, this.leftPos + GUI_WIDTH / 2, this.topPos + 8, 0xFFFFD700);

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        if (this.currentTab == 0) {
            renderNauticalMapTab(g, mouseX, mouseY);
        } else if (this.currentTab == 1) {
            renderArbitrageTab(g, mouseX, mouseY);
        } else if (this.currentTab == 2) {
            renderFieldGuideTab(g, mouseX, mouseY);
        } else {
            renderPortUpgradesTab(g, mouseX, mouseY);
        }
    }

    private void renderNauticalMapTab(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        ItemStack journal = getJournalStack();
        List<RouteJournalItem.RouteEntry> routes = journal.isEmpty() ? List.of() : RouteJournalItem.getRoutes(journal);
        int selectedIdx = journal.isEmpty() ? 0 : RouteJournalItem.getSelectedIndex(journal);

        int mapX = this.leftPos + 10;
        int mapY = this.topPos + 44;
        int mapW = 176;
        int mapH = 180;

        g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFF10283E);
        g.outline(mapX, mapY, mapW, mapH, 0xFF5C4328);

        for (int gx = 28; gx < mapW; gx += 28) {
            g.fill(mapX + gx, mapY + 1, mapX + gx + 1, mapY + mapH - 1, 0x2264B5F6);
        }
        for (int gy = 28; gy < mapH; gy += 28) {
            g.fill(mapX + 1, mapY + gy, mapX + mapW - 1, mapY + gy + 1, 0x2264B5F6);
        }

        g.text(this.font, "§eN▲", mapX + mapW - 18, mapY + 4, 0xFFFFD700, false);

        BlockPos playerPos = (this.minecraft != null && this.minecraft.player != null)
                ? this.minecraft.player.blockPosition() : BlockPos.ZERO;

        double maxDist = 250.0;
        for (RouteJournalItem.RouteEntry entry : routes) {
            double dx = Math.abs(entry.pos().getX() - playerPos.getX());
            double dz = Math.abs(entry.pos().getZ() - playerPos.getZ());
            maxDist = Math.max(maxDist, Math.max(dx, dz) * 1.25);
        }

        int centerX = mapX + mapW / 2;
        int centerY = mapY + mapH / 2;
        double scale = (mapW / 2.0 - 14.0) / maxDist;

        if (!routes.isEmpty() && selectedIdx >= 0 && selectedIdx < routes.size()) {
            RouteJournalItem.RouteEntry sel = routes.get(selectedIdx);
            int tx = Mth.clamp(centerX + (int) ((sel.pos().getX() - playerPos.getX()) * scale), mapX + 8, mapX + mapW - 8);
            int tz = Mth.clamp(centerY + (int) ((sel.pos().getZ() - playerPos.getZ()) * scale), mapY + 8, mapY + mapH - 8);
            for (int step = 0; step <= 24; step += 2) {
                int lx = centerX + (tx - centerX) * step / 24;
                int lz = centerY + (tz - centerY) * step / 24;
                g.fill(lx - 1, lz - 1, lx + 1, lz + 1, 0xFFFFD700);
            }
        }

        g.fill(centerX - 3, centerY - 3, centerX + 3, centerY + 3, 0xFFFFFFFF);
        g.fill(centerX - 2, centerY - 2, centerX + 2, centerY + 2, 0xFF00E5FF);
        g.text(this.font, "§7±" + (int) maxDist + "m", mapX + 4, mapY + mapH - 11, 0xFFAAAAAA, false);

        int listX = this.leftPos + 192;
        int listY = this.topPos + 44;
        int listW = 146;
        g.text(this.font, Component.translatable("gui.currents_of_trade.atlas.harbors_header").getString()
                + " (" + routes.size() + "/" + RouteJournalItem.MAX_ROUTES + ")", listX, listY, 0xFF1B2D3E, false);

        RouteJournalItem.RouteEntry hoveredEntry = null;
        int hoveredIndex = -1;
        boolean canEdit = !journal.isEmpty();

        for (int i = 0; i < routes.size(); i++) {
            RouteJournalItem.RouteEntry entry = routes.get(i);
            MaritimeTradeRegion region = MaritimeTradeRegion.byId(entry.regionId());
            int hx = Mth.clamp(centerX + (int) ((entry.pos().getX() - playerPos.getX()) * scale), mapX + 8, mapX + mapW - 8);
            int hz = Mth.clamp(centerY + (int) ((entry.pos().getZ() - playerPos.getZ()) * scale), mapY + 8, mapY + mapH - 8);

            boolean isSelected = (i == selectedIdx);
            int markerCol = 0xFF000000 | region.getColor();
            if (isSelected) {
                g.fill(hx - 5, hz - 5, hx + 5, hz + 5, 0xFFFFD700);
            }
            g.fill(hx - 3, hz - 3, hx + 3, hz + 3, markerCol);

            if (Math.abs(mouseX - hx) <= 5 && Math.abs(mouseY - hz) <= 5) {
                hoveredEntry = entry;
                hoveredIndex = i;
            }

            int rowY = listY + 13 + i * 16;
            boolean rowHover = mouseX >= listX && mouseX <= listX + listW - (canEdit ? 14 : 0) && mouseY >= rowY && mouseY <= rowY + 14;
            int rowBg = isSelected ? 0xFF2B4C65 : (rowHover ? 0xFF243B52 : 0xFF182838);
            g.fill(listX, rowY, listX + listW, rowY + 14, rowBg);
            g.outline(listX, rowY, listW, 14, isSelected ? 0xFFD4AF37 : 0xFF3A536B);
            g.fill(listX + 2, rowY + 3, listX + 6, rowY + 11, markerCol);

            int dist = (int) Math.sqrt(playerPos.distSqr(entry.pos()));
            String distStr = dist + "m";
            int distW = this.font.width(distStr);
            HarborSpecialization spec = entry.specialization();
            String specPrefix = spec != HarborSpecialization.NONE ? (spec.getIcon() + " ") : "";
            String label = specPrefix + this.font.plainSubstrByWidth(entry.name(), listW - distW - 34 - this.font.width(specPrefix)) + " §7L" + entry.level();
            g.text(this.font, label, listX + 9, rowY + 3, isSelected ? 0xFFFFD700 : 0xFFE8EEF5, false);
            g.text(this.font, distStr, listX + listW - distW - (canEdit ? 15 : 4), rowY + 3, isSelected ? 0xFF80DEEA : 0xFF90A4AE, false);

            if (canEdit) {
                int delX = listX + listW - 13;
                int delY = rowY + 1;
                boolean delHover = mouseX >= delX && mouseX <= delX + 11 && mouseY >= delY && mouseY <= delY + 12;
                g.fill(delX, delY, delX + 11, delY + 12, delHover ? 0xFFB71C1C : 0xFF2A1515);
                g.outline(delX, delY, 11, 12, delHover ? 0xFFFF5252 : 0xFF6B2222);
                g.text(this.font, "✕", delX + 3, delY + 2, delHover ? 0xFFFFFFFF : 0xFFE57373, false);

                if (delHover) {
                    g.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("gui.currents_of_trade.atlas.delete_harbor_tooltip", entry.name())), mouseX, mouseY);
                } else if (rowHover) {
                    hoveredEntry = entry;
                    hoveredIndex = i;
                }
            } else if (rowHover) {
                hoveredEntry = entry;
                hoveredIndex = i;
            }
        }

        if (routes.isEmpty()) {
            drawWrapped(g, Component.translatable("gui.currents_of_trade.atlas.no_harbors"), listX, listY + 18, listW, 0xFF4E342E);
        }

        if (hoveredEntry != null) {
            MaritimeTradeRegion reg = MaritimeTradeRegion.byId(hoveredEntry.regionId());
            int dist = (int) Math.sqrt(playerPos.distSqr(hoveredEntry.pos()));
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal("§e§l⚓ " + hoveredEntry.name() + " §7(Lv." + hoveredEntry.level() + ")"));
            if (hoveredEntry.specialization() != HarborSpecialization.NONE) {
                tip.add(Component.translatable("tooltip.currents_of_trade.spec_active", hoveredEntry.specialization().getShortBadge()));
            }
            tip.add(Component.translatable("gui.currents_of_trade.atlas.coords", hoveredEntry.pos().getX(), hoveredEntry.pos().getZ(), dist));
            tip.add(Component.translatable("tooltip.currents_of_trade.chart_region", reg.getDisplayName()));
            tip.add(reg.getExportDescription());
            tip.add(reg.getImportDescription());
            if (this.minecraft != null && this.minecraft.level != null) {
                HarborTradeOffer bounty = reg.getUrgentBountyOffer(this.minecraft.level, hoveredEntry.pos());
                if (bounty != null && !bounty.getCostA().isEmpty()) {
                    ItemStack boosted = MaritimeMarketEvent.getCurrent(this.minecraft.level)
                            .applyPayoutBonus(bounty.getCostA(), bounty.getResult(), reg);
                    String summary = bounty.getCostA().getCount() + "x " + bounty.getCostA().getHoverName().getString()
                            + " -> " + boosted.getCount() + "x " + boosted.getHoverName().getString();
                    tip.add(Component.translatable("tooltip.currents_of_trade.harbor_daily_bounty", summary));
                }
            }
            if (canEdit && hoveredIndex != selectedIdx) {
                tip.add(Component.translatable("gui.currents_of_trade.atlas.click_to_select"));
            }
            g.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
        }
    }

    private void renderArbitrageTab(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int startX = this.leftPos + 10;
        int startY = this.topPos + 44;
        int cardW = GUI_WIDTH - 20;

        // Live World Market Event Banner (24px tall)
        MaritimeMarketEvent activeEvent = MaritimeMarketEvent.getCurrent(this.minecraft != null ? this.minecraft.level : null);
        int daysLeft = MaritimeMarketEvent.getDaysRemaining(this.minecraft != null ? this.minecraft.level : null);
        int evColor = 0xFF000000 | activeEvent.getColor();
        g.fill(startX, startY, startX + cardW, startY + 24, 0xFF142434);
        g.outline(startX, startY, cardW, 24, evColor);
        g.fill(startX, startY, startX + 4, startY + 24, evColor);

        String bannerHeader = activeEvent == MaritimeMarketEvent.CALM_SEAS
                ? Component.translatable("gui.currents_of_trade.atlas.market_calm", activeEvent.getDisplayName(), daysLeft).getString()
                : Component.translatable("gui.currents_of_trade.atlas.market_active", activeEvent.getDisplayName(), activeEvent.getBonusPercent(), daysLeft).getString();
        drawClampedText(g, bannerHeader, startX + 8, startY + 3, cardW - 14, evColor);
        drawClampedText(g, activeEvent.getDescription().getString(), startX + 8, startY + 13, cardW - 14, 0xFFCFD8DC);

        int cardH = 37;
        int iconBayW = 62;
        int textMaxW = cardW - iconBayW - 12;

        MaritimeTradeRegion[] regions = MaritimeTradeRegion.values();
        ItemStack[][] regionIcons = {
                { new ItemStack(CurrentsofTrade.SILK_BALE.get()), new ItemStack(CurrentsofTrade.FRANKINCENSE_TEARS.get()), new ItemStack(CurrentsofTrade.DAMASCUS_STEEL.get()) },
                { new ItemStack(CurrentsofTrade.AMBER_VIAL.get()), new ItemStack(CurrentsofTrade.NARWHAL_IVORY.get()), new ItemStack(CurrentsofTrade.AMMONITE_FOSSIL.get()) },
                { new ItemStack(CurrentsofTrade.SANDALWOOD.get()), new ItemStack(CurrentsofTrade.DRAGONS_BLOOD_RESIN.get()), new ItemStack(CurrentsofTrade.CACAO_ELIXIR.get()) },
                { new ItemStack(CurrentsofTrade.FINE_PORCELAIN.get()), new ItemStack(CurrentsofTrade.TYRIAN_PURPLE.get()), new ItemStack(CurrentsofTrade.TEA_BRICK.get()) }
        };

        ItemStack hoveredStack = ItemStack.EMPTY;

        for (int i = 0; i < regions.length; i++) {
            MaritimeTradeRegion r = regions[i];
            int boxY = startY + 27 + i * (cardH + 2);
            int accentCol = 0xFF000000 | r.getColor();

            g.fill(startX, boxY, startX + cardW, boxY + cardH, 0xFF182838);
            int bayX = startX + cardW - iconBayW;
            g.fill(bayX, boxY + 1, startX + cardW - 1, boxY + cardH - 1, 0xFF101C28);
            g.fill(bayX, boxY + 1, bayX + 1, boxY + cardH - 1, 0x885C7A99);

            g.outline(startX, boxY, cardW, cardH, accentCol);
            g.fill(startX, boxY, startX + 4, boxY + cardH, accentCol);

            g.text(this.font, "⚓ " + r.getDisplayName().getString(), startX + 8, boxY + 3, accentCol, true);
            drawClampedText(g, r.getExportDescription().getString(), startX + 8, boxY + 14, textMaxW, 0xFFE0E0E0);
            drawClampedText(g, r.getImportDescription().getString(), startX + 8, boxY + 24, textMaxW, 0xFFE0E0E0);

            for (int k = 0; k < regionIcons[i].length; k++) {
                int ix = bayX + 4 + k * 19;
                int iy = boxY + 10;
                ItemStack icon = regionIcons[i][k];
                g.item(icon, ix, iy);
                if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16) {
                    hoveredStack = icon;
                }
            }
        }

        if (!hoveredStack.isEmpty()) {
            g.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
        }
    }

    private void renderFieldGuideTab(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int startX = this.leftPos + 10;
        int startY = this.topPos + 44;
        int cardW = GUI_WIDTH - 20;
        int cardH = 39;

        g.text(this.font, Component.translatable("gui.currents_of_trade.atlas.guide_header"), startX, startY, 0xFF1B2D3E, false);

        String[] titleKeys = {
                "gui.currents_of_trade.atlas.guide_crates_title",
                "gui.currents_of_trade.atlas.guide_docks_title",
                "gui.currents_of_trade.atlas.guide_corsairs_title",
                "gui.currents_of_trade.atlas.guide_storms_title"
        };
        String[] line1Keys = {
                "gui.currents_of_trade.atlas.guide_crates_l1",
                "gui.currents_of_trade.atlas.guide_docks_l1",
                "gui.currents_of_trade.atlas.guide_corsairs_l1",
                "gui.currents_of_trade.atlas.guide_storms_l1"
        };
        String[] line2Keys = {
                "gui.currents_of_trade.atlas.guide_crates_l2",
                "gui.currents_of_trade.atlas.guide_docks_l2",
                "gui.currents_of_trade.atlas.guide_corsairs_l2",
                "gui.currents_of_trade.atlas.guide_storms_l2"
        };
        int[] accents = { 0xFFE69A28, 0xFF4FC3F7, 0xFFEF5350, 0xFF7E57C2 };
        ItemStack[][] icons = {
                { new ItemStack(CurrentsofTrade.SPICE_CRATE.get()), new ItemStack(CurrentsofTrade.FISH_CRATE.get()) },
                { new ItemStack(CurrentsofTrade.MOORING_BOLLARD_ITEM.get()), new ItemStack(CurrentsofTrade.ANIMAL_CAGE.get()) },
                { new ItemStack(CurrentsofTrade.SWIVEL_HARPOON.get()), new ItemStack(CurrentsofTrade.SHIP_REPAIR_KIT.get()) },
                { new ItemStack(CurrentsofTrade.STORM_GLASS.get()), new ItemStack(CurrentsofTrade.TRAWL_NET.get()) }
        };

        ItemStack hoveredStack = ItemStack.EMPTY;

        for (int i = 0; i < 4; i++) {
            int boxY = startY + 12 + i * (cardH + 3);
            int bayW = 44;
            int bayX = startX + cardW - bayW;

            g.fill(startX, boxY, startX + cardW, boxY + cardH, 0xFF182838);
            g.fill(bayX, boxY + 1, startX + cardW - 1, boxY + cardH - 1, 0xFF101C28);
            g.fill(bayX, boxY + 1, bayX + 1, boxY + cardH - 1, 0x885C7A99);
            g.outline(startX, boxY, cardW, cardH, accents[i]);
            g.fill(startX, boxY, startX + 4, boxY + cardH, accents[i]);

            int textW = cardW - bayW - 14;
            drawClampedText(g, Component.translatable(titleKeys[i]).getString(), startX + 8, boxY + 4, textW, accents[i]);
            drawClampedText(g, Component.translatable(line1Keys[i]).getString(), startX + 8, boxY + 15, textW, 0xFFE8EEF5);
            drawClampedText(g, Component.translatable(line2Keys[i]).getString(), startX + 8, boxY + 25, textW, 0xFFB0BEC5);

            for (int k = 0; k < icons[i].length; k++) {
                int ix = bayX + 4 + k * 19;
                int iy = boxY + 11;
                g.item(icons[i][k], ix, iy);
                if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iy && mouseY < iy + 16) {
                    hoveredStack = icons[i][k];
                }
            }
        }

        if (!hoveredStack.isEmpty()) {
            g.setTooltipForNextFrame(this.font, hoveredStack, mouseX, mouseY);
        }
    }

    private void drawWrapped(GuiGraphicsExtractor g, Component comp, int x, int y, int maxW, int color) {
        int ly = y;
        for (var line : this.font.split(comp, maxW)) {
            g.text(this.font, line, x, ly, color, false);
            ly += 9;
        }
    }

    private void drawClampedText(GuiGraphicsExtractor g, String text, int x, int y, int maxWidth, int color) {
        int w = this.font.width(text);
        int argb = (color & 0xFF000000) == 0 ? (0xFF000000 | color) : color;
        if (w <= maxWidth) {
            g.text(this.font, text, x, y, argb, true);
        } else {
            float scale = (float) maxWidth / (float) w;
            g.pose().pushMatrix();
            g.pose().translate(x, y);
            g.pose().scale(scale, scale);
            g.text(this.font, text, 0, 0, argb, true);
            g.pose().popMatrix();
        }
    }

    private void renderPortUpgradesTab(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int startX = this.leftPos + 10;
        int startY = this.topPos + 44;
        int rowW = GUI_WIDTH - 20;

        g.text(this.font, Component.translatable("gui.currents_of_trade.atlas.upgrades_header"), startX, startY, 0xFF1B2D3E, false);

        String[] names = {
                "Lv.1 " + Component.translatable("harbor.currents_of_trade.level.1").getString(),
                "Lv.2 " + Component.translatable("harbor.currents_of_trade.level.2").getString(),
                "Lv.3 " + Component.translatable("harbor.currents_of_trade.level.3").getString(),
                "Lv.4 " + Component.translatable("harbor.currents_of_trade.level.4").getString(),
                "Lv.5 " + Component.translatable("harbor.currents_of_trade.level.5").getString()
        };
        String[] stats = {
                Component.translatable("gui.currents_of_trade.atlas.tier_stats", 18, 60, 10).getString(),
                Component.translatable("gui.currents_of_trade.atlas.tier_stats", 27, 45, 16).getString(),
                Component.translatable("gui.currents_of_trade.atlas.tier_stats", 36, 30, 22).getString(),
                Component.translatable("gui.currents_of_trade.atlas.tier_stats", 45, 20, 28).getString(),
                Component.translatable("gui.currents_of_trade.atlas.tier_stats", 54, 10, 32).getString()
        };
        String[] costs = {
                Component.translatable("gui.currents_of_trade.atlas.cost_1").getString(),
                Component.translatable("gui.currents_of_trade.atlas.cost_2").getString(),
                Component.translatable("gui.currents_of_trade.atlas.cost_3").getString(),
                Component.translatable("gui.currents_of_trade.atlas.cost_4").getString(),
                Component.translatable("gui.currents_of_trade.atlas.cost_5").getString()
        };
        ItemStack[] icons = {
                new ItemStack(Items.OAK_BOAT),
                new ItemStack(Items.OAK_PLANKS),
                new ItemStack(Items.IRON_INGOT),
                new ItemStack(CurrentsofTrade.SILK_BALE.get()),
                new ItemStack(Items.HEART_OF_THE_SEA)
        };

        int y = startY + 12;
        for (int i = 0; i < 5; i++) {
            boolean isMax = (i == 4);
            int bg = isMax ? 0xFF263B52 : 0xFF182838;
            int border = isMax ? 0xFFD4AF37 : 0xFF3A536B;
            int titleCol = isMax ? 0xFFFFD700 : 0xFFFFFFFF;

            g.fill(startX, y, startX + rowW, y + 21, bg);
            g.outline(startX, y, rowW, 21, border);

            g.item(icons[i], startX + 3, y + 2);
            g.text(this.font, "§l" + names[i], startX + 22, y + 2, titleCol, true);
            g.text(this.font, stats[i], startX + 22, y + 11, 0xFFCFD8DC, true);

            int costW = this.font.width(costs[i]);
            g.text(this.font, costs[i], startX + rowW - costW - 5, y + 6, 0xFFFFE082, true);
            y += 23;
        }

        int tipY = y + 2;
        int tipH = 50;
        g.fill(startX, tipY, startX + rowW, tipY + tipH, 0xFF142830);
        g.outline(startX, tipY, rowW, tipH, 0xFF2E7D6B);
        g.item(new ItemStack(Items.REDSTONE), startX + 4, tipY + 16);
        drawWrapped(g, Component.translatable("gui.currents_of_trade.atlas.redstone_guide"), startX + 24, tipY + 5, rowW - 30, 0xFFE0E0E0);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (this.currentTab == 0 && button == 0) {
            InteractionHand editableHand = resolveEditableHand();
            ItemStack journal = getJournalStack();
            List<RouteJournalItem.RouteEntry> routes = journal.isEmpty() ? List.of() : RouteJournalItem.getRoutes(journal);
            if (!journal.isEmpty() && !routes.isEmpty() && this.minecraft != null && this.minecraft.player != null) {
                BlockPos playerPos = this.minecraft.player.blockPosition();
                int mapX = this.leftPos + 10;
                int mapY = this.topPos + 44;
                int mapW = 176;
                int mapH = 180;
                int listX = this.leftPos + 192;
                int listY = this.topPos + 44;
                int listW = 146;

                double maxDist = 250.0;
                for (RouteJournalItem.RouteEntry entry : routes) {
                    double dx = Math.abs(entry.pos().getX() - playerPos.getX());
                    double dz = Math.abs(entry.pos().getZ() - playerPos.getZ());
                    maxDist = Math.max(maxDist, Math.max(dx, dz) * 1.25);
                }
                int centerX = mapX + mapW / 2;
                int centerY = mapY + mapH / 2;
                double scale = (mapW / 2.0 - 14.0) / maxDist;

                for (int i = 0; i < routes.size(); i++) {
                    RouteJournalItem.RouteEntry entry = routes.get(i);
                    int hx = Mth.clamp(centerX + (int) ((entry.pos().getX() - playerPos.getX()) * scale), mapX + 8, mapX + mapW - 8);
                    int hz = Mth.clamp(centerY + (int) ((entry.pos().getZ() - playerPos.getZ()) * scale), mapY + 8, mapY + mapH - 8);
                    int rowY = listY + 13 + i * 16;

                    int delX = listX + listW - 13;
                    int delY = rowY + 1;
                    boolean hitDel = mouseX >= delX && mouseX <= delX + 11 && mouseY >= delY && mouseY <= delY + 12;

                    if (hitDel) {
                        RouteJournalItem.removeRouteByIndex(journal, i);
                        ClientPacketDistributor.sendToServer(new ModPayloads.SelectJournalRoutePayload(editableHand == InteractionHand.OFF_HAND, -i - 1));
                        this.minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F, 1.2F);
                        return true;
                    }

                    boolean hitMap = Math.abs(mouseX - hx) <= 5 && Math.abs(mouseY - hz) <= 5;
                    boolean hitList = mouseX >= listX && mouseX <= listX + listW - 14 && mouseY >= rowY && mouseY <= rowY + 14;

                    if (hitMap || hitList) {
                        RouteJournalItem.setSelectedIndex(journal, i);
                        ClientPacketDistributor.sendToServer(new ModPayloads.SelectJournalRoutePayload(editableHand == InteractionHand.OFF_HAND, i));
                        this.minecraft.player.playSound(SoundEvents.BOOK_PAGE_TURN, 0.85F, 1.15F);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
