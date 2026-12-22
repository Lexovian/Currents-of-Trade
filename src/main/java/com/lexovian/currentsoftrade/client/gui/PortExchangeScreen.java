package com.lexovian.currentsoftrade.client.gui;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.network.ModPayloads;
import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu;
import com.lexovian.currentsoftrade.world.market.HarborEconomyData;
import com.lexovian.currentsoftrade.world.market.MaritimeMarketEvent;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import com.lexovian.currentsoftrade.world.market.PortExchangeCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Dual-mode Maritime Commerce Screen:
 * <ul>
 *   <li><b>Port Exchange (Customs &amp; Treasury):</b> Harbor Treasury, Daily Port Tariffs &amp; Voyage Insurance.</li>
 *   <li><b>Market Stalls (Spice / Luxury / Relic):</b> 2-tab daily rotating regional Buy &amp; Wanted/Sell boards.</li>
 * </ul>
 */
public class PortExchangeScreen extends AbstractContainerScreen<PortExchangeMenu> {

    private static final int W = 266;
    private static final int H = 216;
    private static final int ROWS_PER_PAGE = 5;
    private static final int ROW_H = 24;

    private int activeTab = 0; // Stalls: 0=Buy, 1=Wanted/Sell; Customs: 2=Treasury
    private int scrollOffset = 0;

    private Button tabBuyBtn, tabSellBtn;
    private Button sellAllBtn;
    private Button dep1Btn, dep16Btn, depAllBtn;
    private Button wd1Btn, wd16Btn, wd64Btn;
    private Button collectTariffsBtn, buyInsuranceBtn;
    private final List<Button> rowActionButtons = new ArrayList<>();

    private record BuyRow(int catalogIdx, PortExchangeCatalog.ExchangeEntry entry, int buyPrice, int stock, int maxStock) {}
    private record SellRow(int catalogIdx, PortExchangeCatalog.ExchangeEntry entry, int ownedCount, int maxDistPct, int demandDelta, int unitPrice, boolean wantedToday, boolean spotlight) {}

    private List<BuyRow> cachedBuyRows = List.of();
    private List<SellRow> cachedSellRows = List.of();
    private int cachedSellAllTotal = 0;

    public PortExchangeScreen(PortExchangeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 256, 224);
        this.activeTab = menu.getSnapshot().isCustomsOnly() ? 2 : 0;
    }

    @Override
    protected void init() {
        super.init();
        this.rowActionButtons.clear();
        int x = this.leftPos;
        int y = this.topPos;
        boolean customs = this.menu.getSnapshot().isCustomsOnly();
        if (customs) this.activeTab = 2;

        this.tabBuyBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.currents_of_trade.exchange_tab_buy"), b -> switchTab(0))
                .bounds(x + 8, y + 36, 122, 17).build());
        this.tabSellBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.currents_of_trade.exchange_tab_sell"), b -> switchTab(1))
                .bounds(x + 136, y + 36, 122, 17).build());

        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            final int rowSlot = i;
            Button rowBtn = this.addRenderableWidget(Button.builder(Component.empty(), b -> onRowActionClicked(rowSlot))
                    .bounds(x + W - 56, y + 60 + i * ROW_H + 3, 44, 17).build());
            this.rowActionButtons.add(rowBtn);
        }

        this.sellAllBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.currents_of_trade.exchange_sell_all"),
                b -> sendAction(PortExchangeMenu.ACTION_SELL_ALL, 0, 0))
                .bounds(x + 8, y + H - 25, W - 16, 18).build());

        // Customs & Treasury Controls (cleanly spaced when customs-only!)
        int cy = y + 40;
        this.dep1Btn = this.addRenderableWidget(Button.builder(Component.literal("+1"),
                b -> sendAction(PortExchangeMenu.ACTION_DEPOSIT, 1, 0)).bounds(x + 14, cy + 32, 34, 17).build());
        this.dep16Btn = this.addRenderableWidget(Button.builder(Component.literal("+16"),
                b -> sendAction(PortExchangeMenu.ACTION_DEPOSIT, 16, 0)).bounds(x + 51, cy + 32, 36, 17).build());
        this.depAllBtn = this.addRenderableWidget(Button.builder(Component.translatable("gui.currents_of_trade.exchange_all"),
                b -> sendAction(PortExchangeMenu.ACTION_DEPOSIT, 0, 0)).bounds(x + 90, cy + 32, 40, 17).build());

        this.wd1Btn = this.addRenderableWidget(Button.builder(Component.literal("-1"),
                b -> sendAction(PortExchangeMenu.ACTION_WITHDRAW, 1, 0)).bounds(x + 138, cy + 32, 34, 17).build());
        this.wd16Btn = this.addRenderableWidget(Button.builder(Component.literal("-16"),
                b -> sendAction(PortExchangeMenu.ACTION_WITHDRAW, 16, 0)).bounds(x + 175, cy + 32, 36, 17).build());
        this.wd64Btn = this.addRenderableWidget(Button.builder(Component.literal("-64"),
                b -> sendAction(PortExchangeMenu.ACTION_WITHDRAW, 64, 0)).bounds(x + 214, cy + 32, 38, 17).build());

        this.collectTariffsBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.currents_of_trade.exchange_collect_tariffs"),
                b -> sendAction(PortExchangeMenu.ACTION_COLLECT_TARIFFS, 0, 0))
                .bounds(x + 150, cy + 72, 102, 18).build());

        this.buyInsuranceBtn = this.addRenderableWidget(Button.builder(
                Component.translatable("gui.currents_of_trade.exchange_buy_insurance", HarborEconomyData.INSURANCE_COST_DBL),
                b -> sendAction(PortExchangeMenu.ACTION_BUY_INSURANCE, 0, 0))
                .bounds(x + 148, cy + 114, 104, 18).build());

        rebuildData();
    }

    public void onServerSynced() {
        rebuildData();
    }

    private void switchTab(int tab) {
        if (this.menu.getSnapshot().isCustomsOnly()) return;
        this.activeTab = tab;
        this.scrollOffset = 0;
        rebuildData();
    }

    private void sendAction(int action, int paramA, int paramB) {
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new ModPayloads.PortExchangeActionPayload(
                this.menu.getSnapshot().exchangePos(), action, paramA, paramB));
    }

    private void onRowActionClicked(int rowSlot) {
        int idx = scrollOffset + rowSlot;
        boolean bulk = net.minecraft.client.Minecraft.getInstance().hasShiftDown();
        if (activeTab == 0) {
            if (idx >= 0 && idx < cachedBuyRows.size()) {
                BuyRow r = cachedBuyRows.get(idx);
                sendAction(PortExchangeMenu.ACTION_BUY, r.catalogIdx(), bulk ? 4 : 1);
            }
        } else if (activeTab == 1) {
            if (idx >= 0 && idx < cachedSellRows.size()) {
                SellRow r = cachedSellRows.get(idx);
                if (r.ownedCount() >= r.entry().sellQty()) {
                    sendAction(PortExchangeMenu.ACTION_SELL, r.catalogIdx(), bulk ? 2 : 1);
                }
            }
        }
    }

    private void rebuildData() {
        PortExchangeMenu.SyncSnapshot snap = this.menu.getSnapshot();
        if (snap.isCustomsOnly()) {
            this.activeTab = 2;
            this.cachedBuyRows = List.of();
            this.cachedSellRows = List.of();
            this.cachedSellAllTotal = 0;
            updateWidgetStates();
            return;
        }

        MaritimeTradeRegion region = this.menu.getRegion();
        HarborSpecialization spec = this.menu.getSpecialization();
        PortExchangeCatalog.StallCategory cat = snap.stallCategory();
        MaritimeMarketEvent activeEvent = this.minecraft != null && this.minecraft.level != null
                ? MaritimeMarketEvent.getCurrent(this.minecraft.level) : MaritimeMarketEvent.CALM_SEAS;
        List<PortExchangeCatalog.ExchangeEntry> all = PortExchangeCatalog.getAll();
        int maxStock = HarborEconomyData.getMaxDailyStock(snap.harborLevel(), spec);

        // Tab 0: Today's rotating Buy pool rolled by server (5-9 distinct items scaling with Harbor Level)
        List<BuyRow> buys = new ArrayList<>();
        for (int idx : snap.dailyBuyIds()) {
            if (idx >= 0 && idx < all.size()) {
                PortExchangeCatalog.ExchangeEntry e = all.get(idx);
                int buyPrice = PortExchangeCatalog.getStallBuyPrice(e, region);
                buys.add(new BuyRow(idx, e, buyPrice, this.menu.getRemainingStock(idx), maxStock));
            }
        }
        this.cachedBuyRows = buys;

        // Tab 1: Today's Wanted requests (top, even if owned==0) + any other owned goods in this stall's category
        List<SellRow> sells = new ArrayList<>();
        Set<Integer> added = new HashSet<>();
        int totalSellAll = 0;
        Inventory inv = this.minecraft != null && this.minecraft.player != null ? this.minecraft.player.getInventory() : null;

        int[] wantedIds = snap.dailyWantedIds();
        for (int wi = 0; wi < wantedIds.length; wi++) {
            int idx = wantedIds[wi];
            if (idx < 0 || idx >= all.size() || !added.add(idx)) continue;
            PortExchangeCatalog.ExchangeEntry e = all.get(idx);
            boolean spotlight = (wi == 0);
            int[] ownedAndDist = scanInventoryFor(inv, e, snap.harborKey());
            int delta = this.menu.getDemandDelta(idx);
            int unitPrice = HarborEconomyData.computeBalancedSellPrice(region, spec, activeEvent, e, delta + (spotlight ? 15 : 0), ownedAndDist[1]);
            if (ownedAndDist[0] > 0 && ownedAndDist[2] == 1) {
                int localBuy = PortExchangeCatalog.getStallBuyPrice(e, region);
                int restockCap = localBuy >= 2 ? (localBuy - 1) : 1;
                unitPrice = Math.min(unitPrice, Math.max(1, Math.min(restockCap, (int) Math.round(localBuy * 0.75D))));
            }
            totalSellAll += (ownedAndDist[0] / e.sellQty()) * unitPrice;
            sells.add(new SellRow(idx, e, ownedAndDist[0], ownedAndDist[1], delta, unitPrice, true, spotlight));
        }

        for (int i = 0; i < all.size(); i++) {
            if (added.contains(i)) continue;
            PortExchangeCatalog.ExchangeEntry e = all.get(i);
            if (e.category() != cat) continue;
            int[] ownedAndDist = scanInventoryFor(inv, e, snap.harborKey());
            if (ownedAndDist[0] <= 0) continue;
            int delta = this.menu.getDemandDelta(i);
            int unitPrice = HarborEconomyData.computeBalancedSellPrice(region, spec, activeEvent, e, delta, ownedAndDist[1]);
            if (ownedAndDist[2] == 1) {
                int localBuy = PortExchangeCatalog.getStallBuyPrice(e, region);
                int restockCap = localBuy >= 2 ? (localBuy - 1) : 1;
                unitPrice = Math.min(unitPrice, Math.max(1, Math.min(restockCap, (int) Math.round(localBuy * 0.75D))));
            }
            totalSellAll += (ownedAndDist[0] / e.sellQty()) * unitPrice;
            sells.add(new SellRow(i, e, ownedAndDist[0], ownedAndDist[1], delta, unitPrice, false, false));
        }
        this.cachedSellRows = sells;
        this.cachedSellAllTotal = totalSellAll;

        int listSize = activeTab == 0 ? cachedBuyRows.size() : cachedSellRows.size();
        int maxScroll = Math.max(0, listSize - ROWS_PER_PAGE);
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;

        updateWidgetStates();
    }

    /** Returns {ownedCount, maxDistanceBonusPct, allSameOriginFlag (1 if all owned stacks came from this harbor)}. */
    private static int[] scanInventoryFor(Inventory inv, PortExchangeCatalog.ExchangeEntry e, net.minecraft.core.BlockPos harborKey) {
        int count = 0;
        int maxDist = 0;
        boolean hasNonSameOrigin = false;
        if (inv != null) {
            for (int s = 0; s < inv.getContainerSize(); s++) {
                ItemStack st = inv.getItem(s);
                if (!st.isEmpty() && st.getItem() == e.item()) {
                    count += st.getCount();
                    if (PortExchangeCatalog.isSameOriginHarbor(st, harborKey)) {
                        continue;
                    }
                    hasNonSameOrigin = true;
                    maxDist = Math.max(maxDist, PortExchangeCatalog.computeDistanceBonusPercent(st, harborKey));
                }
            }
        }
        int allSameOrigin = (count > 0 && !hasNonSameOrigin) ? 1 : 0;
        return new int[]{count, maxDist, allSameOrigin};
    }

    private void updateWidgetStates() {
        PortExchangeMenu.SyncSnapshot snap = this.menu.getSnapshot();
        boolean customs = snap.isCustomsOnly();
        int playerDbl = this.minecraft != null && this.minecraft.player != null
                ? PortExchangeMenu.countInventoryDoubloons(this.minecraft.player) : 0;
        boolean isCreative = this.minecraft != null && this.minecraft.player != null && this.minecraft.player.getAbilities().instabuild;
        int totalFunds = playerDbl + snap.treasury();

        this.tabBuyBtn.visible = !customs;
        this.tabSellBtn.visible = !customs;
        this.tabBuyBtn.active = !customs && (activeTab != 0);
        this.tabSellBtn.active = !customs && (activeTab != 1);

        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            Button btn = rowActionButtons.get(i);
            int idx = scrollOffset + i;
            if (!customs && activeTab == 0 && idx < cachedBuyRows.size()) {
                BuyRow r = cachedBuyRows.get(idx);
                btn.visible = true;
                if (!isCreative && r.stock() <= 0) {
                    btn.active = false;
                    btn.setMessage(Component.literal("0/" + r.maxStock()));
                } else {
                    btn.active = isCreative || totalFunds >= r.buyPrice();
                    btn.setMessage(Component.translatable("gui.currents_of_trade.exchange_btn_buy"));
                }
            } else if (!customs && activeTab == 1 && idx < cachedSellRows.size()) {
                SellRow r = cachedSellRows.get(idx);
                btn.visible = true;
                btn.active = r.ownedCount() >= r.entry().sellQty();
                btn.setMessage(Component.translatable("gui.currents_of_trade.exchange_btn_sell"));
            } else {
                btn.visible = false;
                btn.active = false;
            }
        }

        this.sellAllBtn.visible = (!customs && activeTab == 1);
        this.sellAllBtn.active = (!customs && activeTab == 1 && cachedSellAllTotal > 0);
        this.sellAllBtn.setMessage(cachedSellAllTotal > 0
                ? Component.translatable("gui.currents_of_trade.exchange_sell_all_amt", cachedSellAllTotal)
                : Component.translatable("gui.currents_of_trade.exchange_sell_all"));

        boolean treasuryHasRoom = snap.treasury() < 99999;
        this.dep1Btn.visible = customs; this.dep1Btn.active = customs && treasuryHasRoom && playerDbl >= 1;
        this.dep16Btn.visible = customs; this.dep16Btn.active = customs && treasuryHasRoom && playerDbl >= 16;
        this.depAllBtn.visible = customs; this.depAllBtn.active = customs && treasuryHasRoom && playerDbl > 0;
        this.wd1Btn.visible = customs; this.wd1Btn.active = customs && snap.treasury() >= 1;
        this.wd16Btn.visible = customs; this.wd16Btn.active = customs && snap.treasury() >= 16;
        this.wd64Btn.visible = customs; this.wd64Btn.active = customs && snap.treasury() >= 64;
        this.collectTariffsBtn.visible = customs;
        this.collectTariffsBtn.active = customs && treasuryHasRoom && snap.pendingTariffs() > 0;
        this.buyInsuranceBtn.visible = customs;
        this.buyInsuranceBtn.active = customs && !snap.insuranceActive() && (isCreative || totalFunds >= HarborEconomyData.INSURANCE_COST_DBL);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        rebuildData();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.menu.getSnapshot().isCustomsOnly()) {
            int listSize = activeTab == 0 ? cachedBuyRows.size() : cachedSellRows.size();
            int maxScroll = Math.max(0, listSize - ROWS_PER_PAGE);
            if (maxScroll > 0) {
                scrollOffset = Math.max(0, Math.min(maxScroll, scrollOffset - (scrollY > 0 ? 1 : -1)));
                updateWidgetStates();
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = this.leftPos;
        int y = this.topPos;
        PortExchangeMenu.SyncSnapshot snap = this.menu.getSnapshot();
        boolean customs = snap.isCustomsOnly();

        int headerBg = customs ? 0xFF1F3B57 : switch (snap.stallCategory()) {
            case SPICE -> 0xFF6B2818;
            case LUXURY -> 0xFF3E2258;
            case RELIC -> 0xFF174D52;
        };

        // Outer beveled nautical panel
        g.fill(x, y, x + W, y + H, 0xFF2B241D);
        g.fill(x + 2, y + 2, x + W - 2, y + H - 2, 0xFFD9CBB3);
        g.fill(x + 4, y + 4, x + W - 4, y + 32, headerBg);
        g.fill(x + 4, y + 32, x + W - 4, y + 33, 0xFFB8923A);

        int playerDbl = this.minecraft != null && this.minecraft.player != null
                ? PortExchangeMenu.countInventoryDoubloons(this.minecraft.player) : 0;

        // Right-aligned Doubloon & Treasury counter so large balances never overflow the right panel border
        String fundsStr = playerDbl + " (+" + snap.treasury() + ")";
        int fundsW = this.font.width(fundsStr);
        int fundsTextX = x + W - 8 - fundsW;
        int fundsIconX = fundsTextX - 18;
        int titleMaxW = Math.max(96, fundsIconX - (x + 12));

        String blockTitle = Component.translatable("block.currents_of_trade." + (customs ? "harbor_customs_house" : snap.mode())).getString();
        String topLine = this.font.plainSubstrByWidth(blockTitle + " - " + snap.harborName(), titleMaxW);
        g.text(this.font, topLine, x + 9, y + 8, 0xFFF5E6C4, true);

        MaritimeTradeRegion reg = this.menu.getRegion();
        String subLine = Component.translatable("region.currents_of_trade." + reg.getId()).getString() + " (Lv." + snap.harborLevel() + ")";
        g.text(this.font, this.font.plainSubstrByWidth(subLine, titleMaxW), x + 9, y + 20, 0xFFE3D7BE, false);

        g.item(new ItemStack(CurrentsofTrade.DOUBLOON.get()), fundsIconX, y + 10);
        g.text(this.font, fundsStr, fundsTextX, y + 14, 0xFFFFD86B, true);

        if (customs) {
            renderTreasuryView(g, x, y, snap);
            return;
        }

        // Stall main frame
        int boxTop = y + 57;
        int boxBottom = activeTab == 1 ? y + H - 29 : y + H - 8;
        g.fill(x + 8, boxTop, x + W - 8, boxBottom, 0xFF8C7B63);
        g.fill(x + 9, boxTop + 1, x + W - 9, boxBottom - 1, 0xFFF1E8D6);

        if (activeTab == 0) {
            renderBuyRows(g, x, y);
            renderScrollbar(g, x, y + 60, ROWS_PER_PAGE * ROW_H - 2, cachedBuyRows.size());
        } else {
            renderSellRows(g, x, y);
            renderScrollbar(g, x, y + 60, ROWS_PER_PAGE * ROW_H - 2, cachedSellRows.size());
        }
    }

    private void renderScrollbar(GuiGraphicsExtractor g, int x, int trackTop, int trackH, int totalItems) {
        if (totalItems <= ROWS_PER_PAGE) return;
        int sx = x + W - 11;
        g.fill(sx, trackTop, sx + 2, trackTop + trackH, 0xFFB8AA90);
        int thumbH = Math.max(16, (trackH * ROWS_PER_PAGE) / totalItems);
        int maxScroll = totalItems - ROWS_PER_PAGE;
        int thumbY = trackTop + ((trackH - thumbH) * scrollOffset) / Math.max(1, maxScroll);
        g.fill(sx, thumbY, sx + 2, thumbY + thumbH, 0xFF6B5335);
    }

    private void renderBuyRows(GuiGraphicsExtractor g, int x, int y) {
        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            int idx = scrollOffset + i;
            if (idx >= cachedBuyRows.size()) break;
            BuyRow r = cachedBuyRows.get(idx);
            int ry = y + 60 + i * ROW_H;
            int bg = (i % 2 == 0) ? 0xFFEAE0CA : 0xFFE2D6BC;
            g.fill(x + 11, ry, x + W - 12, ry + ROW_H - 2, bg);

            ItemStack icon = new ItemStack(r.entry().item(), r.entry().buyQty());
            g.item(icon, x + 14, ry + 3);
            g.itemDecorations(this.font, icon, x + 14, ry + 3);

            String name = this.font.plainSubstrByWidth(icon.getHoverName().getString(), 118);
            g.text(this.font, name, x + 34, ry + 4, 0xFF231D16, false);

            String sub = r.buyPrice() + " Dbl (" + r.entry().buyQty() + "x)  [" + r.stock() + "/" + r.maxStock() + "]";
            int subColor = r.stock() <= 0 ? 0xFFA63A3A : 0xFF7D5312;
            g.text(this.font, sub, x + 34, ry + 13, subColor, false);
        }
        String hint = Component.translatable("gui.currents_of_trade.stall_daily_hint").getString();
        g.text(this.font, this.font.plainSubstrByWidth(hint, cachedBuyRows.size() > ROWS_PER_PAGE ? 185 : 235), x + 13, y + H - 20, 0xFF6B5E4E, false);
        if (cachedBuyRows.size() > ROWS_PER_PAGE) {
            int first = scrollOffset + 1;
            int last = Math.min(cachedBuyRows.size(), scrollOffset + ROWS_PER_PAGE);
            String pg = first + "-" + last + "/" + cachedBuyRows.size();
            g.text(this.font, pg, x + W - 13 - this.font.width(pg), y + H - 20, 0xFF6B5335, false);
        }
    }

    private void renderSellRows(GuiGraphicsExtractor g, int x, int y) {
        if (cachedSellRows.isEmpty()) {
            g.centeredText(this.font,
                    Component.translatable("gui.currents_of_trade.exchange_no_cargo"),
                    x + W / 2, y + 104, 0xFF6A5D4D);
            return;
        }
        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            int idx = scrollOffset + i;
            if (idx >= cachedSellRows.size()) break;
            SellRow r = cachedSellRows.get(idx);
            int ry = y + 60 + i * ROW_H;
            int bg = r.spotlight() ? 0xFFF3E2B3 : ((i % 2 == 0) ? 0xFFEAE0CA : 0xFFE2D6BC);
            g.fill(x + 11, ry, x + W - 11, ry + ROW_H - 2, bg);

            ItemStack icon = new ItemStack(r.entry().item(), Math.max(1, Math.min(64, r.ownedCount())));
            g.item(icon, x + 14, ry + 3);
            if (r.ownedCount() > 0) {
                g.itemDecorations(this.font, icon, x + 14, ry + 3);
            }

            String prefix = r.spotlight() ? "★ " : (r.wantedToday() ? "• " : "");
            String name = this.font.plainSubstrByWidth(prefix + icon.getHoverName().getString(), 118);
            g.text(this.font, name, x + 34, ry + 3, r.ownedCount() >= r.entry().sellQty() ? 0xFF231D16 : 0xFF706558, false);

            String baseTxt = r.unitPrice() + " Dbl/" + r.entry().sellQty() + "x";
            g.text(this.font, baseTxt, x + 34, ry + 13, 0xFF7D5312, false);

            int tagX = x + 106;
            if (r.spotlight()) {
                g.text(this.font, "+15%", tagX, ry + 13, 0xFF9C6200, false);
                tagX += 30;
            } else if (r.demandDelta() > 0) {
                g.text(this.font, "+" + r.demandDelta() + "%", tagX, ry + 13, 0xFF1A7A3A, false);
                tagX += 30;
            } else if (r.demandDelta() < 0) {
                g.text(this.font, r.demandDelta() + "%", tagX, ry + 13, 0xFFB02A2A, false);
                tagX += 30;
            }
            if (r.maxDistPct() > 0) {
                g.text(this.font, "L+" + r.maxDistPct() + "%", tagX, ry + 13, 0xFF1F5D99, false);
            }
        }
    }

    private void renderTreasuryView(GuiGraphicsExtractor g, int x, int y, PortExchangeMenu.SyncSnapshot snap) {
        int cy = y + 40;
        g.fill(x + 8, cy - 2, x + W - 8, y + H - 8, 0xFF8C7B63);
        g.fill(x + 9, cy - 1, x + W - 9, y + H - 9, 0xFFF1E8D6);

        // Section 1: Harbor Treasury
        g.fill(x + 12, cy + 4, x + W - 12, cy + 56, 0xFFE6DCC6);
        g.text(this.font, Component.translatable("gui.currents_of_trade.exchange_treasury_bal", snap.treasury()),
                x + 16, cy + 10, 0xFF231D16, false);
        g.text(this.font, Component.translatable("gui.currents_of_trade.exchange_deposit_withdraw"),
                x + 16, cy + 21, 0xFF5C5040, false);

        // Section 2: Daily Port Tariffs
        g.fill(x + 12, cy + 62, x + W - 12, cy + 100, 0xFFE6DCC6);
        g.text(this.font, this.font.plainSubstrByWidth(
                Component.translatable("gui.currents_of_trade.exchange_tariffs_title").getString(), 132),
                x + 16, cy + 66, 0xFF231D16, false);
        int maxTariffs = HarborEconomyData.getMaxPendingTariffs(snap.harborLevel());
        boolean tariffsFull = snap.pendingTariffs() >= maxTariffs && maxTariffs > 0;
        if (tariffsFull) {
            g.text(this.font, this.font.plainSubstrByWidth(
                    Component.translatable("gui.currents_of_trade.exchange_tariffs_pending", snap.pendingTariffs()).getString(), 132),
                    x + 16, cy + 77, 0xFFD96B00, false);
            g.text(this.font, this.font.plainSubstrByWidth(
                    Component.translatable("gui.currents_of_trade.exchange_tariffs_limit").getString(), 132),
                    x + 16, cy + 88, 0xFFD96B00, false);
        } else {
            g.text(this.font, this.font.plainSubstrByWidth(
                    Component.translatable("gui.currents_of_trade.exchange_tariffs_pending", snap.pendingTariffs()).getString(), 132),
                    x + 16, cy + 81, 0xFF1A7A3A, false);
        }

        // Section 3: Voyage Cargo Insurance
        g.fill(x + 12, cy + 106, x + W - 12, cy + 160, 0xFFE6DCC6);
        g.text(this.font, this.font.plainSubstrByWidth(
                Component.translatable("gui.currents_of_trade.exchange_insurance_title").getString(), 128),
                x + 16, cy + 112, 0xFF231D16, false);
        Component insStatus = snap.insuranceActive()
                ? Component.translatable("gui.currents_of_trade.exchange_insurance_active", snap.insuranceHoursLeft()).withStyle(ChatFormatting.DARK_GREEN)
                : Component.translatable("gui.currents_of_trade.exchange_insurance_inactive").withStyle(ChatFormatting.DARK_GRAY);
        g.text(this.font, insStatus, x + 16, cy + 125, 0xFF231D16, false);
        g.text(this.font, this.font.plainSubstrByWidth(
                Component.translatable("gui.currents_of_trade.exchange_insurance_desc").getString(), W - 32),
                x + 16, cy + 143, 0xFF5C5040, false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {}

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (this.menu.getSnapshot().isCustomsOnly()) return;

        int x = this.leftPos;
        int y = this.topPos;
        MaritimeTradeRegion reg = this.menu.getRegion();
        HarborSpecialization spec = this.menu.getSpecialization();
        MaritimeMarketEvent evt = this.minecraft != null && this.minecraft.level != null
                ? MaritimeMarketEvent.getCurrent(this.minecraft.level) : MaritimeMarketEvent.CALM_SEAS;

        for (int i = 0; i < ROWS_PER_PAGE; i++) {
            int ry = y + 60 + i * ROW_H;
            if (mouseX >= x + 12 && mouseX <= x + W - 60 && mouseY >= ry + 1 && mouseY <= ry + ROW_H - 2) {
                int idx = scrollOffset + i;
                if (activeTab == 0 && idx < cachedBuyRows.size()) {
                    BuyRow r = cachedBuyRows.get(idx);
                    ItemStack st = new ItemStack(r.entry().item());
                    List<Component> lines = new ArrayList<>();
                    lines.add(st.getHoverName().copy().withStyle(ChatFormatting.GOLD));
                    String tierLabel = r.entry().exportRegion() == reg ? "Local Export"
                            : (!r.entry().isHighDemandIn(reg) ? "Transit Stock (+1 Dbl)" : "Imported Lot");
                    lines.add(Component.literal(r.buyPrice() + " Dbl -> " + r.entry().buyQty() + "x (" + tierLabel + ")").withStyle(ChatFormatting.YELLOW));
                    lines.add(Component.literal("Stock: " + r.stock() + "/" + r.maxStock() + " / day").withStyle(r.stock() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
                    StringBuilder dem = new StringBuilder();
                    for (MaritimeTradeRegion dr : r.entry().demandRegions()) {
                        if (dem.length() > 0) dem.append(", ");
                        dem.append(Component.translatable("region.currents_of_trade." + dr.getId()).getString());
                    }
                    lines.add(Component.literal("-> " + dem).withStyle(ChatFormatting.AQUA));
                    g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                } else if (activeTab == 1 && idx < cachedSellRows.size()) {
                    SellRow r = cachedSellRows.get(idx);
                    ItemStack st = new ItemStack(r.entry().item());
                    int base = r.entry().getRegionalSellBase(reg);
                    int evtPct = (evt != null && evt.appliesTo(st, reg)) ? evt.getBonusPercent() : 0;
                    int fpPct = (spec == HarborSpecialization.FREE_PORT) ? 20 : 0;
                    int buyRef = r.entry().buyCostDbl();
                    int net = r.unitPrice() - buyRef;

                    List<Component> lines = new ArrayList<>();
                    lines.add(st.getHoverName().copy().withStyle(ChatFormatting.GOLD));
                    if (r.spotlight()) {
                        lines.add(Component.translatable("gui.currents_of_trade.stall_spotlight").withStyle(ChatFormatting.YELLOW));
                    }
                    String tierTag = r.entry().isHighDemandIn(reg) ? "High Demand"
                            : (reg == r.entry().exportRegion() ? "Home Export (-20%)" : "Neutral");
                    lines.add(Component.literal("Base (" + tierTag + "): " + base + " Dbl").withStyle(ChatFormatting.GRAY));
                    if (r.demandDelta() != 0) {
                        lines.add(Component.literal("Supply/Demand: " + (r.demandDelta() > 0 ? "+" : "") + r.demandDelta() + "%")
                                .withStyle(r.demandDelta() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
                    }
                    if (r.maxDistPct() > 0) {
                        lines.add(Component.literal("Long-Haul Distance: +" + r.maxDistPct() + "%").withStyle(ChatFormatting.AQUA));
                    }
                    if (evtPct > 0) {
                        lines.add(Component.literal("Market Event: +" + evtPct + "%").withStyle(ChatFormatting.LIGHT_PURPLE));
                    }
                    if (fpPct > 0) {
                        lines.add(Component.literal("Free Port: +" + fpPct + "%").withStyle(ChatFormatting.YELLOW));
                    }
                    ChatFormatting netCol = net > 0 ? ChatFormatting.GREEN : (net < 0 ? ChatFormatting.RED : ChatFormatting.GRAY);
                    lines.add(Component.literal("Payout: " + r.unitPrice() + " Dbl (" + (net >= 0 ? "+" : "") + net + " vs buy " + buyRef + ")")
                            .withStyle(netCol));
                    g.setComponentTooltipForNextFrame(this.font, lines, mouseX, mouseY);
                }
                break;
            }
        }
    }
}
