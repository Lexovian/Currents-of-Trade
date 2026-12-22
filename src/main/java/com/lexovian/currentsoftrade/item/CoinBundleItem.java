package com.lexovian.currentsoftrade.item;

import com.lexovian.currentsoftrade.CurrentsofTrade;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/**
 * Merchant's Coin Bundle — compact leather pouch holding up to 512 Doubloons (8 full stacks)
 * in a single inventory slot with vanilla Bundle-style click deposit/withdrawal and quick hand use.
 */
public class CoinBundleItem extends Item {

    public static final int MAX_COINS = 512;
    private static final String TAG_COINS = "StoredDoubloons";

    public CoinBundleItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static int getStoredCoins(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return 0;
        return Mth.clamp(cd.copyTag().getInt(TAG_COINS), 0, MAX_COINS);
    }

    public static void setStoredCoins(ItemStack stack, int count) {
        int clamped = Mth.clamp(count, 0, MAX_COINS);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(TAG_COINS, clamped));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return getStoredCoins(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int coins = getStoredCoins(stack);
        return Math.min(13, 1 + (coins * 12) / MAX_COINS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xFFD54F;
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack bundle, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || bundle.getCount() != 1 || !slot.allowModification(player)
                || slot instanceof net.minecraft.world.inventory.ResultSlot
                || slot instanceof net.minecraft.world.inventory.MerchantResultSlot) {
            return false;
        }
        ItemStack slotStack = slot.getItem();
        int stored = getStoredCoins(bundle);

        // Right-click bundle onto empty slot -> withdraw up to 64 Doubloons into that slot
        if (slotStack.isEmpty()) {
            if (stored <= 0) return false;
            int withdraw = Math.min(64, stored);
            ItemStack out = new ItemStack(CurrentsofTrade.DOUBLOON.get(), withdraw);
            if (!slot.mayPlace(out)) return false;
            slot.safeInsert(out);
            int taken = withdraw - out.getCount();
            if (taken > 0) {
                setStoredCoins(bundle, stored - taken);
                player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.65F, 1.35F);
                return true;
            }
            return false;
        }

        // Right-click bundle onto Doubloon stack -> deposit into bundle
        if (slotStack.is(CurrentsofTrade.DOUBLOON.get()) && slot.mayPickup(player)) {
            int space = MAX_COINS - stored;
            if (space <= 0) return false;
            int take = Math.min(space, slotStack.getCount());
            ItemStack removed = slot.safeTake(take, take, player);
            if (!removed.isEmpty()) {
                setStoredCoins(bundle, stored + removed.getCount());
                player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.55F, 1.25F);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack bundle, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || bundle.getCount() != 1 || !slot.allowModification(player)
                || slot instanceof net.minecraft.world.inventory.ResultSlot
                || slot instanceof net.minecraft.world.inventory.MerchantResultSlot) {
            return false;
        }
        int stored = getStoredCoins(bundle);

        // Right-click empty cursor onto bundle -> pop up to 64 Doubloons onto cursor
        if (other.isEmpty()) {
            if (stored <= 0) return false;
            int withdraw = Math.min(64, stored);
            access.set(new ItemStack(CurrentsofTrade.DOUBLOON.get(), withdraw));
            setStoredCoins(bundle, stored - withdraw);
            player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.65F, 1.35F);
            return true;
        }

        // Right-click Doubloon stack onto bundle -> deposit into bundle
        if (other.is(CurrentsofTrade.DOUBLOON.get())) {
            int space = MAX_COINS - stored;
            if (space <= 0) return false;
            int take = Math.min(space, other.getCount());
            other.shrink(take);
            setStoredCoins(bundle, stored + take);
            player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.55F, 1.25F);
            return true;
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack bundle = player.getItemInHand(hand);
        if (!level.isClientSide) {
            int stored = getStoredCoins(bundle);
            if (player.isShiftKeyDown()) {
                // Sneak + Right-Click: sweep all loose Doubloons from inventory into bundle
                int space = MAX_COINS - stored;
                if (space <= 0) {
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.coin_bundle_full", MAX_COINS), true);
                    return InteractionResultHolder.sidedSuccess(bundle, level.isClientSide);
                }
                int deposited = 0;
                for (int i = 0; i < player.getInventory().getContainerSize() && space > 0; i++) {
                    ItemStack invStack = player.getInventory().getItem(i);
                    if (invStack.is(CurrentsofTrade.DOUBLOON.get())) {
                        int take = Math.min(space, invStack.getCount());
                        invStack.shrink(take);
                        if (invStack.isEmpty()) {
                            player.getInventory().setItem(i, ItemStack.EMPTY);
                        }
                        deposited += take;
                        space -= take;
                    }
                }
                if (deposited > 0) {
                    int next = stored + deposited;
                    setStoredCoins(bundle, next);
                    player.getInventory().setChanged();
                    level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.75F, 1.25F);
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.coin_bundle_deposited", deposited, next, MAX_COINS), true);
                } else {
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.coin_bundle_no_coins"), true);
                }
            } else {
                // Normal Right-Click: withdraw up to 64 Doubloons
                if (stored <= 0) {
                    player.displayClientMessage(Component.translatable("message.currents_of_trade.coin_bundle_empty"), true);
                    return InteractionResultHolder.sidedSuccess(bundle, level.isClientSide);
                }
                int withdraw = Math.min(64, stored);
                ItemStack out = new ItemStack(CurrentsofTrade.DOUBLOON.get(), withdraw);
                int remaining = stored - withdraw;
                setStoredCoins(bundle, remaining);
                if (!player.getInventory().add(out)) {
                    player.drop(out, false);
                }
                player.getInventory().setChanged();
                level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.85F, 1.35F);
                player.displayClientMessage(Component.translatable("message.currents_of_trade.coin_bundle_withdrawn", withdraw, remaining, MAX_COINS), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(bundle, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int coins = getStoredCoins(stack);
        tooltip.add(Component.translatable("tooltip.currents_of_trade.coin_bundle.stored", coins, MAX_COINS));
        tooltip.add(Component.translatable("tooltip.currents_of_trade.coin_bundle.usage"));
        tooltip.add(Component.translatable("tooltip.currents_of_trade.coin_bundle.quick"));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
