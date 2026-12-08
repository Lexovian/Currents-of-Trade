package com.lexovian.currentsoftrade.world.inventory;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import com.lexovian.currentsoftrade.block.entity.AnchorPointBlockEntity;
import com.lexovian.currentsoftrade.entity.TradeBoatEntity;
import com.lexovian.currentsoftrade.item.DoubloonItem;
import com.lexovian.currentsoftrade.item.NauticalChartItem;
import com.lexovian.currentsoftrade.item.RouteJournalItem;
import com.lexovian.currentsoftrade.world.harbor.HarborSavedData;
import com.lexovian.currentsoftrade.world.harbor.HarborSpecialization;
import com.lexovian.currentsoftrade.world.harbor.HarborTradeOffer;
import com.lexovian.currentsoftrade.world.market.MaritimeTradeRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RequestTradeMenu extends AbstractContainerMenu {

    private final Container tradeContainer;
    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final BlockPos currentPos;
    private final Player player;
    private final Level level;

    private int selectedTradeIndex = 0;

    // Staged batch trade orders (Shopping Cart)
    private final List<ItemStack> stagedPayments = new ArrayList<>();
    private final List<ItemStack> stagedRewards = new ArrayList<>();
    private final List<AnchorPointBlockEntity.TradePresetEntry> stagedPresetEntries = new ArrayList<>();
    private BlockPos stagedTargetPos = null;
    private int stagedTradeCount = 0;
    private int stagedItemCount = 0;
    private int cargoSurcharge = 0;

    public static final int SLOT_CHART = 0;
    public static final int SLOT_FEE = 1;
    public static final int SLOT_COST_A = 2;
    public static final int SLOT_COST_B = 3;

    // Client-side constructor
    public RequestTradeMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, ContainerLevelAccess.NULL, BlockPos.ZERO, createDefaultData());
    }

    // Server-side constructor
    public RequestTradeMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access, BlockPos currentPos) {
        this(containerId, playerInventory, access, currentPos, createDefaultData());
    }

    private static SimpleContainerData createDefaultData() {
        SimpleContainerData d = new SimpleContainerData(9);
        d.set(6, 18);
        return d;
    }

    public RequestTradeMenu(int containerId, Inventory playerInventory, ContainerLevelAccess access, BlockPos currentPos, ContainerData data) {
        super(CurrentsofTrade.REQUEST_TRADE_MENU.get(), containerId);
        checkContainerDataCount(data, 9);

        this.tradeContainer = new SimpleContainer(4) {
            @Override
            public void setChanged() {
                super.setChanged();
                RequestTradeMenu.this.slotsChanged(this);
            }
        };
        this.data = data;
        this.access = access;
        this.currentPos = currentPos;
        this.player = playerInventory.player;
        this.level = playerInventory.player.level();

        // Slot 0: Nautical Chart or Route Journal (x=24, y=36)
        this.addSlot(new Slot(this.tradeContainer, SLOT_CHART, 24, 36) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof NauticalChartItem || stack.getItem() instanceof RouteJournalItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Slot 1: Doubloon Fee (x=64, y=36)
        this.addSlot(new Slot(this.tradeContainer, SLOT_FEE, 64, 36) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof DoubloonItem;
            }
        });

        // Slot 2: Cost A (x=24, y=87)
        this.addSlot(new Slot(this.tradeContainer, SLOT_COST_A, 24, 87));

        // Slot 3: Cost B (x=44, y=87)
        this.addSlot(new Slot(this.tradeContainer, SLOT_COST_B, 44, 87));

        // Player Inventory (3 rows x 9 columns at x=18, y=147)
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 18 + col * 18, 147 + row * 18));
            }
        }

        // Player Hotbar (9 slots at x=18, y=207)
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 18 + col * 18, 207));
        }

        this.addDataSlots(data);
        this.addDataSlot(this.guildDiscountPct);
        if (this.player != null && this.player.level() instanceof net.minecraft.server.level.ServerLevel sl) {
            this.guildDiscountPct.set((int) Math.round(com.lexovian.currentsoftrade.world.harbor.GuildReputationData.get(sl)
                    .getRank(this.player.getUUID()).feeDiscount * 100.0D));
        }
    }

    private final net.minecraft.world.inventory.DataSlot guildDiscountPct = net.minecraft.world.inventory.DataSlot.standalone();

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        if (!this.level.isClientSide() && this.level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            BlockPos liveTarget = hasValidChart() ? getTargetPos() : null;
            if (!this.stagedPayments.isEmpty() && (this.stagedTargetPos == null || !this.stagedTargetPos.equals(liveTarget))) {
                resetStagedOrder(this.player);
            }
            ItemStack chart = getChartStack();
            if (hasValidChart() && liveTarget != null) {
                if (chart.getItem() instanceof RouteJournalItem) {
                    RouteJournalItem.syncActiveHarborTrades(chart, liveTarget, serverLevel);
                } else {
                    var savedData = HarborSavedData.get(serverLevel);
                    List<HarborTradeOffer> liveTrades = savedData.getTrades(liveTarget);
                    String liveSpec = savedData.getHarborSpecialization(liveTarget).getId();
                    net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, chart, tag -> {
                        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
                        for (HarborTradeOffer offer : liveTrades) {
                            list.add(offer.toTag(serverLevel.registryAccess()));
                        }
                        tag.put("HarborTrades", list);
                        tag.putString("Specialization", liveSpec);
                    });
                }
            }
            List<HarborTradeOffer> currentOffers = getHarborTrades();
            if (this.selectedTradeIndex >= currentOffers.size()) {
                this.selectedTradeIndex = 0;
            }
        }
        this.broadcastChanges();
    }

    @Override
    public void broadcastChanges() {
        if (!this.level.isClientSide()) {
            this.access.execute((lvl, pos) -> {
                BlockEntity be = lvl.getBlockEntity(pos);
                if (be instanceof AnchorPointBlockEntity anchor) {
                    this.data.set(0, anchor.getRemainingCooldownSeconds());
                    this.data.set(1, anchor.getHarborStatus().ordinal());
                    this.data.set(6, anchor.getCargoSlotCount());
                    this.data.set(7, anchor.hasSavedTradePreset() ? 1 : 0);
                    this.data.set(8, anchor.getSpecialization().getIndex());
                }
            });
            this.data.set(2, this.stagedTradeCount);
            this.data.set(3, this.stagedItemCount);
            this.data.set(4, this.cargoSurcharge);
            this.data.set(5, isArbitrageRouteInternal() ? 1 : 0);
        }
        super.broadcastChanges();
    }

    public BlockPos getCurrentPos() {
        return currentPos;
    }

    public int getSelectedTradeIndex() {
        return selectedTradeIndex;
    }

    public void setSelectedTradeIndex(int index) {
        this.selectedTradeIndex = index;
    }

    public ItemStack getChartStack() {
        return this.tradeContainer.getItem(SLOT_CHART);
    }

    public boolean hasValidChart() {
        ItemStack chart = getChartStack();
        return !chart.isEmpty() && (chart.getItem() instanceof NauticalChartItem || chart.getItem() instanceof RouteJournalItem) && NauticalChartItem.isBound(chart);
    }

    public BlockPos getTargetPos() {
        ItemStack stack = getChartStack();
        if (hasValidChart()) {
            return NauticalChartItem.getTargetPos(stack);
        }
        return null;
    }

    public String getTargetHarborName() {
        ItemStack stack = getChartStack();
        if (hasValidChart()) {
            return NauticalChartItem.getTargetHarbor(stack);
        }
        return "No Chart";
    }

    public List<HarborTradeOffer> getHarborTrades() {
        ItemStack stack = getChartStack();
        if (hasValidChart()) {
            return NauticalChartItem.getHarborTrades(stack, this.level.registryAccess(), this.level);
        }
        return Collections.emptyList();
    }

    public HarborTradeOffer getSelectedTrade() {
        List<HarborTradeOffer> trades = getHarborTrades();
        if (!trades.isEmpty() && selectedTradeIndex >= 0 && selectedTradeIndex < trades.size()) {
            return trades.get(selectedTradeIndex);
        }
        return null;
    }

    public BlockPos resolveOriginPos() {
        if (this.currentPos != null && !this.currentPos.equals(BlockPos.ZERO)) {
            return this.currentPos;
        }
        if (this.player != null && this.player.level() != null) {
            BlockPos pPos = this.player.blockPosition();
            BlockPos nearest = null;
            double bestDistSq = Double.MAX_VALUE;
            for (BlockPos check : BlockPos.betweenClosed(pPos.offset(-10, -6, -10), pPos.offset(10, 6, 10))) {
                if (this.player.level().getBlockEntity(check) instanceof AnchorPointBlockEntity) {
                    double dSq = check.distToCenterSqr(this.player.position());
                    if (dSq < bestDistSq) {
                        bestDistSq = dSq;
                        nearest = check.immutable();
                    }
                }
            }
            return nearest != null ? nearest : pPos;
        }
        return BlockPos.ZERO;
    }

    public double getDistance() {
        BlockPos target = getTargetPos();
        if (target == null) return 0;
        BlockPos origin = resolveOriginPos();
        double dx = origin.getX() - target.getX();
        double dz = origin.getZ() - target.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    public int getBaseFee() {
        double dist = getDistance();
        if (dist <= 0) return 0;
        // Half travel price: 1 Doubloon per 200 blocks
        int fee = Math.max(1, (int) Math.ceil(dist / 200.0));
        if (this.player != null && this.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(CurrentsofTrade.CAPTAINS_TRICORNE.get())) {
            fee = Math.max(1, (int) Math.floor(fee * 0.9));
        }
        int rankDiscPct = this.guildDiscountPct.get();
        if (rankDiscPct > 0 && fee > 1) {
            fee = Math.max(1, (int) Math.floor(fee * (1.0D - (rankDiscPct / 100.0D))));
        }
        return fee;
    }

    public HarborSpecialization getOriginSpecialization() {
        if (this.data != null && this.data.getCount() > 8) {
            return HarborSpecialization.byIndex(this.data.get(8));
        }
        return HarborSpecialization.NONE;
    }

    public boolean isFreePortTradeBonusActive() {
        if (getOriginSpecialization() == HarborSpecialization.FREE_PORT) {
            return true;
        }
        BlockPos target = getTargetPos();
        if (target != null && this.level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            return HarborSavedData.get(serverLevel).getHarborSpecialization(target) == HarborSpecialization.FREE_PORT;
        }
        ItemStack chart = getChartStack();
        if (!chart.isEmpty()) {
            if (chart.getItem() instanceof RouteJournalItem) {
                List<RouteJournalItem.RouteEntry> routes = RouteJournalItem.getRoutes(chart);
                int idx = RouteJournalItem.getSelectedIndex(chart);
                if (idx >= 0 && idx < routes.size()) {
                    return routes.get(idx).specialization() == HarborSpecialization.FREE_PORT;
                }
            } else {
                var tag = chart.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                return HarborSpecialization.byId(tag.getStringOr("Specialization", "none")) == HarborSpecialization.FREE_PORT;
            }
        }
        return false;
    }

    @org.jetbrains.annotations.Nullable
    public MaritimeTradeRegion resolveTargetRegion() {
        ItemStack chart = getChartStack();
        if (!chart.isEmpty()) {
            if (chart.getItem() instanceof RouteJournalItem) {
                List<RouteJournalItem.RouteEntry> routes = RouteJournalItem.getRoutes(chart);
                int idx = RouteJournalItem.getSelectedIndex(chart);
                if (idx >= 0 && idx < routes.size()) {
                    return MaritimeTradeRegion.byId(routes.get(idx).regionId());
                }
            } else {
                var tag = chart.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
                String rId = tag.getStringOr("Region", "");
                if (!rId.isEmpty()) {
                    return MaritimeTradeRegion.byId(rId);
                }
            }
        }
        BlockPos target = getTargetPos();
        if (target != null && this.level != null) {
            return MaritimeTradeRegion.fromLevelAndPos(this.level, target);
        }
        return null;
    }

    public ItemStack applyFreePortRewardBonus(ItemStack costA, ItemStack rawResult) {
        ItemStack res = rawResult.copy();
        if (isFreePortTradeBonusActive() && res.is(CurrentsofTrade.DOUBLOON.get()) && !costA.is(CurrentsofTrade.DOUBLOON.get())) {
            res.setCount(Math.max(res.getCount() + 1, Math.round(res.getCount() * 1.25F)));
        }
        res = com.lexovian.currentsoftrade.world.market.MaritimeMarketEvent.getCurrent(this.level)
                .applyPayoutBonus(costA, res, resolveTargetRegion());
        return res;
    }

    public int getCargoSurcharge() {
        return this.data.get(4);
    }

    public int getRequiredFee() {
        int base = getBaseFee();
        if (base <= 0) return 0;
        int total = base + getCargoSurcharge();
        if (isArbitrageRoute()) {
            total = Math.max(1, (int) Math.ceil(total * 0.5));
        }
        if (getOriginSpecialization() == HarborSpecialization.FREE_PORT) {
            total = Math.max(1, (int) Math.floor(total * 0.75));
        }
        return total;
    }

    public static int getMaxDoubloons() {
        int maxDist = (com.lexovian.currentsoftrade.Config.MAX_VOYAGE_DISTANCE != null)
                ? com.lexovian.currentsoftrade.Config.MAX_VOYAGE_DISTANCE.get() : 6400;
        return Math.max(1, (int) Math.ceil(maxDist / 100.0));
    }

    public boolean isTooExpensive() {
        return getRequiredFee() > getMaxDoubloons();
    }

    public boolean hasEnoughDoubloons() {
        ItemStack feeStack = this.tradeContainer.getItem(SLOT_FEE);
        return !feeStack.isEmpty() && feeStack.getItem() instanceof DoubloonItem
                && feeStack.getCount() >= getRequiredFee();
    }

    public boolean hasRequiredTradeItems() {
        HarborTradeOffer trade = getSelectedTrade();
        if (trade == null) return false;

        ItemStack costA = trade.getCostA();
        ItemStack costB = trade.getCostB();

        boolean aSatisfied = costA.isEmpty() || checkSlotHasItem(SLOT_COST_A, costA) || checkSlotHasItem(SLOT_COST_B, costA);
        boolean bSatisfied = costB.isEmpty();

        if (!costB.isEmpty()) {
            if (checkSlotHasItem(SLOT_COST_A, costA) && checkSlotHasItem(SLOT_COST_B, costB)) {
                bSatisfied = true;
            } else if (checkSlotHasItem(SLOT_COST_B, costA) && checkSlotHasItem(SLOT_COST_A, costB)) {
                bSatisfied = true;
            }
        }

        return aSatisfied && bSatisfied;
    }

    public boolean isTradeItemMatching(ItemStack inSlot, ItemStack required) {
        if (required.isEmpty()) return true;
        if (inSlot.isEmpty()) return false;
        if (!ItemStack.isSameItem(inSlot, required)) return false;
        if (inSlot.getCount() < required.getCount()) return false;
        if (required.isComponentsPatchEmpty()) {
            return true;
        }
        return ItemStack.isSameItemSameComponents(inSlot, required);
    }

    private boolean checkSlotHasItem(int slotIndex, ItemStack required) {
        if (required.isEmpty()) return true;
        ItemStack inSlot = this.tradeContainer.getItem(slotIndex);
        return isTradeItemMatching(inSlot, required);
    }

    public int getCooldownSeconds() {
        return this.data.get(0);
    }

    public AnchorPointBlockEntity.HarborStatus getHarborStatus() {
        int ordinal = this.data.get(1);
        AnchorPointBlockEntity.HarborStatus[] values = AnchorPointBlockEntity.HarborStatus.values();
        if (ordinal >= 0 && ordinal < values.length) {
            return values[ordinal];
        }
        return AnchorPointBlockEntity.HarborStatus.VALID;
    }

    public int getStagedTradeCount() {
        return this.data.get(2);
    }

    public int getStagedItemCount() {
        return this.data.get(3);
    }

    public int getCargoSlotCount() {
        if (this.data != null && this.data.getCount() > 6) {
            int val = this.data.get(6);
            if (val >= 18 && val <= TradeBoatEntity.CARGO_SLOTS) {
                return val;
            }
        }
        if (this.level != null && this.currentPos != null && !this.currentPos.equals(BlockPos.ZERO)) {
            if (this.level.getBlockEntity(this.currentPos) instanceof AnchorPointBlockEntity anchor) {
                return anchor.getCargoSlotCount();
            }
        }
        return 18;
    }

    public boolean hasSavedPreset() {
        return this.data != null && this.data.getCount() > 7 && this.data.get(7) == 1;
    }

    public boolean canRequestTrade() {
        boolean hasTradesToShip = getStagedTradeCount() > 0 || hasRequiredTradeItems();
        return hasValidChart()
                && getHarborStatus() == AnchorPointBlockEntity.HarborStatus.VALID
                && getCooldownSeconds() <= 0
                && !isTooExpensive()
                && hasEnoughDoubloons()
                && hasTradesToShip;
    }

    // Add current trade offer to the staged manifest
    public boolean addCurrentTradeToOrder(Player player, int tradeIndex, boolean maxAll) {
        if (this.level.isClientSide()) return false;
        this.selectedTradeIndex = tradeIndex;
        if (!hasValidChart() || isTooExpensive()) return false;
        if (!hasRequiredTradeItems()) return false;

        HarborTradeOffer trade = getSelectedTrade();
        if (trade == null) return false;

        int maxSlots = getCargoSlotCount();
        int maxIterations = maxAll ? maxSlots * 4 : 1;
        if (trade.isUrgentBounty()) {
            int remainingAllowed = AnchorPointBlockEntity.MAX_DAILY_BOUNTY_CLAIMS - getStagedCountForOffer(trade);
            if (remainingAllowed <= 0) {
                this.level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 1.0F);
                return false;
            }
            maxIterations = Math.min(maxIterations, remainingAllowed);
        }
        int addedCount = 0;
        while (hasRequiredTradeItems()) {
            ItemStack costA = trade.getCostA();
            ItemStack costB = trade.getCostB();
            ItemStack result = applyFreePortRewardBonus(costA, trade.getResult());

            // Check if adding exceeds harbor's level-scaled boat container limit (18..54 slots)
            if (countMergedSlots(this.stagedPayments, costA, costB) > maxSlots
                    || countMergedSlots(this.stagedRewards, result, ItemStack.EMPTY) > maxSlots) {
                if (addedCount == 0) {
                    player.sendOverlayMessage(Component.translatable("message.currents_of_trade.boat_hold_full", maxSlots));
                }
                break;
            }

            // Deduct payment items from slots
            deductRequiredItem(costA);
            if (!costB.isEmpty()) {
                deductRequiredItem(costB);
            }

            // Stage payments
            mergeIntoList(this.stagedPayments, costA.copy());
            if (!costB.isEmpty()) {
                mergeIntoList(this.stagedPayments, costB.copy());
            }

            // Stage rewards
            mergeIntoList(this.stagedRewards, result.copy());

            this.stagedTradeCount++;
            addedCount++;

            if (!maxAll || addedCount >= maxIterations) {
                break;
            }
        }

        if (addedCount > 0) {
            this.stagedTargetPos = getTargetPos();
            recordPresetAddition(trade, addedCount);
            recalculateStagingMetrics();
            ItemStack result = applyFreePortRewardBonus(trade.getCostA(), trade.getResult());
            this.level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1.0F, 1.2F);
            player.sendOverlayMessage(
                    Component.translatable("message.currents_of_trade.trade_staged_success", this.stagedTradeCount, result.getCount() * addedCount, result.getHoverName().getString())
            );
            this.broadcastChanges();
            return true;
        }

        return false;
    }

    private int getStagedCountForOffer(HarborTradeOffer offer) {
        int total = 0;
        for (AnchorPointBlockEntity.TradePresetEntry existing : this.stagedPresetEntries) {
            if (isSameOffer(existing.offer(), offer)) {
                total += existing.count();
            }
        }
        return total;
    }

    private void recordPresetAddition(HarborTradeOffer offer, int count) {
        for (int i = 0; i < this.stagedPresetEntries.size(); i++) {
            AnchorPointBlockEntity.TradePresetEntry existing = this.stagedPresetEntries.get(i);
            if (isSameOffer(existing.offer(), offer)) {
                this.stagedPresetEntries.set(i, new AnchorPointBlockEntity.TradePresetEntry(offer, existing.count() + count));
                return;
            }
        }
        this.stagedPresetEntries.add(new AnchorPointBlockEntity.TradePresetEntry(offer, count));
    }

    private boolean isSameOffer(HarborTradeOffer a, HarborTradeOffer b) {
        return isTradeItemMatching(a.getCostA(), b.getCostA())
                && isTradeItemMatching(b.getCostA(), a.getCostA())
                && isTradeItemMatching(a.getCostB(), b.getCostB())
                && isTradeItemMatching(b.getCostB(), a.getCostB())
                && isTradeItemMatching(a.getResult(), b.getResult())
                && isTradeItemMatching(b.getResult(), a.getResult());
    }

    public boolean repeatLastTradeOrder(Player player) {
        if (this.level.isClientSide() || !hasValidChart() || isTooExpensive()) return false;
        BlockPos origin = resolveOriginPos();
        if (!(this.level.getBlockEntity(origin) instanceof AnchorPointBlockEntity anchor)) {
            return false;
        }
        List<AnchorPointBlockEntity.TradePresetEntry> preset = anchor.getSavedTradePreset();
        if (preset.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.currents_of_trade.trade_preset_empty"));
            return false;
        }

        List<HarborTradeOffer> availableOffers = getHarborTrades();
        if (availableOffers.isEmpty()) return false;

        int maxSlots = getCargoSlotCount();
        int totalAdded = 0;

        for (AnchorPointBlockEntity.TradePresetEntry entry : preset) {
            HarborTradeOffer matchedOffer = null;
            for (HarborTradeOffer candidate : availableOffers) {
                if (isSameOffer(candidate, entry.offer())) {
                    matchedOffer = candidate;
                    break;
                }
            }
            if (matchedOffer == null) continue;

            ItemStack costA = matchedOffer.getCostA();
            ItemStack costB = matchedOffer.getCostB();
            ItemStack result = applyFreePortRewardBonus(costA, matchedOffer.getResult());
            int countForEntry = 0;
            int maxEntryCount = entry.count();
            if (matchedOffer.isUrgentBounty()) {
                maxEntryCount = Math.min(maxEntryCount, Math.max(0, AnchorPointBlockEntity.MAX_DAILY_BOUNTY_CLAIMS - getStagedCountForOffer(matchedOffer)));
            }

            for (int c = 0; c < maxEntryCount; c++) {
                if (countMergedSlots(this.stagedPayments, costA, costB) > maxSlots
                        || countMergedSlots(this.stagedRewards, result, ItemStack.EMPTY) > maxSlots) {
                    break;
                }
                if (!hasItemAcrossSlotsAndInventory(player, costA, costB)) {
                    break;
                }
                consumeFromSlotsOrInventory(player, costA);
                if (!costB.isEmpty()) {
                    consumeFromSlotsOrInventory(player, costB);
                }
                mergeIntoList(this.stagedPayments, costA.copy());
                if (!costB.isEmpty()) {
                    mergeIntoList(this.stagedPayments, costB.copy());
                }
                mergeIntoList(this.stagedRewards, result.copy());
                this.stagedTradeCount++;
                countForEntry++;
                totalAdded++;
            }

            if (countForEntry > 0) {
                recordPresetAddition(matchedOffer, countForEntry);
            }
        }

        if (totalAdded > 0) {
            this.stagedTargetPos = getTargetPos();
            recalculateStagingMetrics();
            this.level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.PLAYERS, 1.0F, 1.25F);
            player.sendOverlayMessage(
                    Component.translatable("message.currents_of_trade.trade_preset_loaded", totalAdded, this.stagedItemCount)
            );
            this.broadcastChanges();
            return true;
        } else {
            player.sendOverlayMessage(Component.translatable("message.currents_of_trade.trade_preset_missing_items"));
            return false;
        }
    }

    private boolean hasItemAcrossSlotsAndInventory(Player player, ItemStack costA, ItemStack costB) {
        if (!costA.isEmpty() && countMatchingItems(player, costA) < costA.getCount()) {
            return false;
        }
        if (!costB.isEmpty()) {
            if (!costA.isEmpty() && ItemStack.isSameItem(costA, costB)) {
                return countMatchingItems(player, costA) >= (costA.getCount() + costB.getCount());
            }
            return countMatchingItems(player, costB) >= costB.getCount();
        }
        return true;
    }

    private int countMatchingItems(Player player, ItemStack required) {
        if (required.isEmpty()) return Integer.MAX_VALUE;
        int total = 0;
        for (int slotIdx : new int[]{SLOT_COST_A, SLOT_COST_B}) {
            ItemStack inSlot = this.tradeContainer.getItem(slotIdx);
            if (isStackSameForTrade(inSlot, required)) {
                total += inSlot.getCount();
            }
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getNonEquipmentItems().size(); i++) {
            ItemStack inInv = inv.getNonEquipmentItems().get(i);
            if (isStackSameForTrade(inInv, required)) {
                total += inInv.getCount();
            }
        }
        BlockPos origin = (this.currentPos != null && !this.currentPos.equals(BlockPos.ZERO))
                ? this.currentPos : player.blockPosition();
        total += AnchorPointBlockEntity.countDepotMatchingItems(this.level, origin, required);
        return total;
    }

    private boolean isStackSameForTrade(ItemStack candidate, ItemStack required) {
        if (candidate.isEmpty() || !ItemStack.isSameItem(candidate, required)) return false;
        if (required.isComponentsPatchEmpty()) return true;
        return ItemStack.isSameItemSameComponents(candidate, required);
    }

    private void consumeFromSlotsOrInventory(Player player, ItemStack required) {
        if (required.isEmpty()) return;
        int needed = required.getCount();

        for (int slotIdx : new int[]{SLOT_COST_A, SLOT_COST_B}) {
            ItemStack inSlot = this.tradeContainer.getItem(slotIdx);
            if (isStackSameForTrade(inSlot, required)) {
                int take = Math.min(needed, inSlot.getCount());
                inSlot.shrink(take);
                needed -= take;
                if (inSlot.isEmpty()) {
                    this.tradeContainer.setItem(slotIdx, ItemStack.EMPTY);
                }
                if (needed <= 0) {
                    this.tradeContainer.setChanged();
                    return;
                }
            }
        }

        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getNonEquipmentItems().size() && needed > 0; i++) {
            ItemStack inInv = inv.getNonEquipmentItems().get(i);
            if (isStackSameForTrade(inInv, required)) {
                int take = Math.min(needed, inInv.getCount());
                inInv.shrink(take);
                needed -= take;
                if (inInv.isEmpty()) {
                    inv.getNonEquipmentItems().set(i, ItemStack.EMPTY);
                }
            }
        }
        if (needed > 0) {
            BlockPos origin = (this.currentPos != null && !this.currentPos.equals(BlockPos.ZERO))
                    ? this.currentPos : player.blockPosition();
            AnchorPointBlockEntity.consumeFromDepotContainers(this.level, origin, required, needed);
        }
        inv.setChanged();
        this.tradeContainer.setChanged();
    }

    public boolean addCurrentTradeToOrder(Player player, int tradeIndex) {
        return addCurrentTradeToOrder(player, tradeIndex, false);
    }

    public boolean addCurrentTradeToOrder(Player player) {
        return addCurrentTradeToOrder(player, this.selectedTradeIndex, false);
    }

    // Reset staged order and refund items to player
    public void resetStagedOrder(Player player) {
        if (this.level.isClientSide()) return;
        for (ItemStack stack : this.stagedPayments) {
            if (!stack.isEmpty()) {
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
        this.stagedPayments.clear();
        this.stagedRewards.clear();
        this.stagedPresetEntries.clear();
        this.stagedTargetPos = null;
        this.stagedTradeCount = 0;
        this.stagedItemCount = 0;
        this.cargoSurcharge = 0;
        this.data.set(2, 0);
        this.data.set(3, 0);
        this.data.set(4, 0);

        this.level.playSound(null, player.blockPosition(), SoundEvents.DISPENSER_DISPENSE, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.currents_of_trade.trade_staged_cleared"));
        this.broadcastChanges();
    }

    private void recalculateStagingMetrics() {
        int totalItems = 0;
        int totalStacks = 0;
        for (ItemStack s : this.stagedPayments) {
            if (!s.isEmpty()) {
                totalItems += s.getCount();
                totalStacks += (int) Math.ceil(s.getCount() / (double) s.getMaxStackSize());
            }
        }
        for (ItemStack s : this.stagedRewards) {
            if (!s.isEmpty()) {
                totalItems += s.getCount();
                totalStacks += (int) Math.ceil(s.getCount() / (double) s.getMaxStackSize());
            }
        }
        this.stagedItemCount = totalItems;
        // Shipping surcharge: +1 Doubloon per 3 item stacks
        int surcharge = totalStacks > 0 ? (int) Math.ceil(totalStacks / 3.0) : 0;
        this.cargoSurcharge = surcharge;
        this.data.set(2, this.stagedTradeCount);
        this.data.set(3, this.stagedItemCount);
        this.data.set(4, this.cargoSurcharge);
        this.data.set(5, isArbitrageRouteInternal() ? 1 : 0);
    }

    public boolean isArbitrageRouteInternal() {
        if (!hasValidChart()) return false;
        BlockPos target = getTargetPos();
        if (target == null) return false;

        MaritimeTradeRegion targetRegion = MaritimeTradeRegion.fromLevelAndPos(this.level, target);
        MaritimeTradeRegion originRegion = MaritimeTradeRegion.fromLevelAndPos(this.level, resolveOriginPos());

        for (AnchorPointBlockEntity.TradePresetEntry entry : this.stagedPresetEntries) {
            if (MaritimeTradeRegion.isArbitrageRoute(originRegion, targetRegion, entry.offer().getResult().getItem())) {
                return true;
            }
        }
        HarborTradeOffer trade = getSelectedTrade();
        if (trade == null) return false;
        return MaritimeTradeRegion.isArbitrageRoute(originRegion, targetRegion, trade.getResult().getItem());
    }

    public boolean isArbitrageRoute() {
        return this.data.get(5) == 1;
    }

    private void mergeIntoList(List<ItemStack> list, ItemStack toAdd) {
        if (toAdd.isEmpty()) return;
        for (ItemStack existing : list) {
            if (ItemStack.isSameItemSameComponents(existing, toAdd)) {
                int space = existing.getMaxStackSize() - existing.getCount();
                int transfer = Math.min(space, toAdd.getCount());
                existing.grow(transfer);
                toAdd.shrink(transfer);
                if (toAdd.isEmpty()) return;
            }
        }
        if (!toAdd.isEmpty()) {
            list.add(toAdd.copy());
        }
    }

    private int countMergedSlots(List<ItemStack> currentList, ItemStack addA, ItemStack addB) {
        List<ItemStack> sim = new ArrayList<>();
        for (ItemStack s : currentList) {
            sim.add(s.copy());
        }
        mergeIntoList(sim, addA.copy());
        mergeIntoList(sim, addB.copy());
        return sim.size();
    }

    public boolean executeRequestTrade(Player player, int requestedTradeIndex) {
        if (this.level.isClientSide()) return false;
        if (!canRequestTrade()) return false;

        BlockPos target = getTargetPos();
        String destHarbor = getTargetHarborName();
        if (target == null) return false;

        BlockPos origin = (this.currentPos != null && !this.currentPos.equals(BlockPos.ZERO))
                ? this.currentPos : player.blockPosition();

        // Locate the deepest/most-centered water surface near the departure dock (avoids hugging the shoreline)
        BlockPos waterStart = TradeBoatEntity.findBestHarborWaterSpawn(this.level, origin);

        if (waterStart == null) {
            player.sendOverlayMessage(Component.translatable("message.currents_of_trade.anchor_not_near_water"));
            return false;
        }

        ItemStack chart = this.tradeContainer.getItem(SLOT_CHART);
        if (!TradeBoatEntity.verifyPortWaterConnection(this.level, waterStart, NauticalChartItem.getWaypoints(chart), target)) {
            player.sendOverlayMessage(Component.translatable("message.currents_of_trade.no_water_connection", destHarbor));
            return false;
        }

        // Auto-stage single trade if player placed items without explicit confirmation
        if (this.stagedTradeCount == 0 && hasRequiredTradeItems()) {
            addCurrentTradeToOrder(player);
        }

        if (this.stagedTradeCount == 0) {
            return false;
        }

        int topWaterY = waterStart.getY();

        // Deduct Doubloon fee (base fee + cargo surcharge)
        int fee = getRequiredFee();
        ItemStack feeStack = this.tradeContainer.getItem(SLOT_FEE);
        feeStack.shrink(fee);
        if (feeStack.isEmpty()) {
            this.tradeContainer.setItem(SLOT_FEE, ItemStack.EMPTY);
        }

        // Resolve home harbor name, save trade preset & route target for Redstone automation, and trigger cooldown
        String homeHarborName = "Home Port";
        if (this.level.getBlockEntity(origin) instanceof AnchorPointBlockEntity anchor) {
            homeHarborName = anchor.getHarborName();
            anchor.setOwnerUUID(player.getUUID());
            if (!this.stagedPresetEntries.isEmpty()) {
                anchor.setSavedTradePreset(this.stagedPresetEntries);
            }
            anchor.setSavedRouteTarget(target, destHarbor, NauticalChartItem.getWaypoints(chart));
            anchor.triggerTravelCooldown();
        }

        // Spawn two-way trade vessel
        double spawnX = waterStart.getX() + 0.5;
        double spawnY = topWaterY + 0.85;
        double spawnZ = waterStart.getZ() + 0.5;

        double dx = (target.getX() + 0.5) - spawnX;
        double dz = (target.getZ() + 0.5) - spawnZ;
        float initialYaw = (float)(Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;

        TradeBoatEntity tradeBoat = new TradeBoatEntity(this.level, spawnX, spawnY, spawnZ);
        tradeBoat.setYRot(initialYaw);
        tradeBoat.setYHeadRot(initialYaw);
        tradeBoat.yRotO = initialYaw;
        tradeBoat.setRouteWaypoints(NauticalChartItem.getWaypoints(chart));
        tradeBoat.setVoyageTarget(target, destHarbor);
        tradeBoat.setSender(player);
        tradeBoat.setCustomName(Component.translatable("entity.currents_of_trade.trade_boat"));
        tradeBoat.setCustomNameVisible(true);

        // Configure as two-way Trade Mission carrying all staged rewards
        tradeBoat.setTradeMission(origin, homeHarborName, this.stagedRewards);
        if (this.level.getBlockEntity(origin) instanceof AnchorPointBlockEntity originAnchor) {
            originAnchor.applyOutboundShipSpecialization(tradeBoat);
        }

        // Put all staged payment items in the boat's inventory for the outbound voyage
        for (int i = 0; i < this.stagedPayments.size() && i < tradeBoat.getContainerSize(); i++) {
            tradeBoat.setItem(i, this.stagedPayments.get(i).copy());
        }

        int countTrades = this.stagedTradeCount;
        int countItems = this.stagedItemCount;
        boolean isArbitrage = isArbitrageRouteInternal();

        // Clear staged lists so removed() won't refund them!
        this.stagedPayments.clear();
        this.stagedRewards.clear();
        this.stagedPresetEntries.clear();
        this.stagedTargetPos = null;
        this.stagedTradeCount = 0;
        this.stagedItemCount = 0;
        this.cargoSurcharge = 0;
        this.data.set(2, 0);
        this.data.set(3, 0);
        this.data.set(4, 0);

        this.level.addFreshEntity(tradeBoat);

        // Sound & departure notification
        this.level.playSound(null, origin, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS, 1.0F, 1.0F);
        player.sendSystemMessage(
                Component.translatable("message.currents_of_trade.trade_departed_batch", destHarbor, countTrades, countItems)
        );
        if (isArbitrage) {
            player.sendSystemMessage(
                    Component.translatable("message.currents_of_trade.arbitrage_route_activated", destHarbor)
            );
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && serverPlayer.level().getServer() != null) {
                net.minecraft.advancements.AdvancementHolder adv = serverPlayer.level().getServer().getAdvancements()
                        .get(net.minecraft.resources.Identifier.fromNamespaceAndPath(CurrentsofTrade.MODID, "silk_road_navigator"));
                if (adv != null) {
                    for (String criterion : adv.value().criteria().keySet()) {
                        serverPlayer.getAdvancements().award(adv, criterion);
                    }
                }
            }
        }

        this.broadcastChanges();
        return true;
    }

    private void deductRequiredItem(ItemStack required) {
        if (required.isEmpty()) return;
        int needed = required.getCount();

        for (int slotIdx : new int[]{SLOT_COST_A, SLOT_COST_B}) {
            ItemStack inSlot = this.tradeContainer.getItem(slotIdx);
            if (!inSlot.isEmpty() && isTradeItemMatching(inSlot, required)) {
                int toTake = Math.min(needed, inSlot.getCount());
                inSlot.shrink(toTake);
                needed -= toTake;
                if (inSlot.isEmpty()) {
                    this.tradeContainer.setItem(slotIdx, ItemStack.EMPTY);
                } else {
                    this.tradeContainer.setItem(slotIdx, inSlot);
                }
                if (needed <= 0) break;
            }
        }
        this.tradeContainer.setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        BlockPos checkPos = (this.currentPos != null && !this.currentPos.equals(BlockPos.ZERO))
                ? this.currentPos : player.blockPosition();
        return player.distanceToSqr(checkPos.getX() + 0.5, checkPos.getY() + 0.5, checkPos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            itemstack = stackInSlot.copy();

            // From Trade Container (0..3) to Player Inventory (4..39)
            if (index < 4) {
                if (!this.moveItemStackTo(stackInSlot, 4, 40, true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // From Player Inventory to Trade Container
                if (stackInSlot.getItem() instanceof NauticalChartItem || stackInSlot.getItem() instanceof RouteJournalItem) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_CHART, SLOT_CHART + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (stackInSlot.getItem() instanceof DoubloonItem) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_FEE, SLOT_FEE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    // Try cost slots
                    if (!this.moveItemStackTo(stackInSlot, SLOT_COST_A, SLOT_COST_B + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stackInSlot.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stackInSlot);
        }
        return itemstack;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        this.clearContainer(player, this.tradeContainer);
        // Refund any staged payment items that haven't been dispatched
        for (ItemStack stack : this.stagedPayments) {
            if (!stack.isEmpty()) {
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
        this.stagedPayments.clear();
        this.stagedRewards.clear();
        this.stagedPresetEntries.clear();
    }
}
