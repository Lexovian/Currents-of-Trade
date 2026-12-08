package com.lexovian.currentsoftrade.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.List;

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
    public String getDescriptionId() {
        return "item.currents_of_trade." + this.id;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents, TooltipFlag isAdvanced) {
        tooltipComponents.add(Component.translatable("tooltip.currents_of_trade." + this.id + ".desc"));
        tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.trade_crate.unpack_hint"));
        tooltipComponents.add(Component.translatable("tooltip.currents_of_trade.commodity." + this.id + ".market"));
        super.appendHoverText(stack, level, tooltipComponents, isAdvanced);
    }
}
