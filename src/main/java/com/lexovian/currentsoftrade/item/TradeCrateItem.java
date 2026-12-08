package com.lexovian.currentsoftrade.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/**
 * Placeable bulk maritime trade crate packing 9 units of a trade commodity into a single compact ship-cargo slot.
 * Can be placed on docks/warehouses, unpacked back into 9 units, or sold wholesale at high-demand harbors.
 */
public class TradeCrateItem extends BlockItem {

    private final String id;

    public TradeCrateItem(String id, Block block, Properties properties) {
        super(block, properties.stacksTo(16));
        this.id = id;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.currents_of_trade." + this.id);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        tooltipComponents.accept(Component.translatable("tooltip.currents_of_trade." + this.id + ".desc"));
        tooltipComponents.accept(Component.translatable("tooltip.currents_of_trade.trade_crate.unpack_hint"));
        tooltipComponents.accept(Component.translatable("tooltip.currents_of_trade.commodity." + this.id + ".market"));
        super.appendHoverText(stack, context, display, tooltipComponents, tooltipFlag);
    }
}
