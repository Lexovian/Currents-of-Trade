package com.lexovian.currentsoftrade.item;


import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PlaceOnWaterBlockItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

import java.util.List;

public class NavigationBuoyItem extends PlaceOnWaterBlockItem {
    public NavigationBuoyItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, @org.jetbrains.annotations.Nullable Level level, List<Component> tooltipComponents, TooltipFlag flag) {
        tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.navigation_buoy.hint"));
        super.appendHoverText(stack, level, tooltipComponents, flag);
    }
}
