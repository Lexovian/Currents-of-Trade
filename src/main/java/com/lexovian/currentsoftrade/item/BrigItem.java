package com.lexovian.currentsoftrade.item;

import com.lexovian.currentsoftrade.entity.BrigEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import net.minecraft.world.level.Level;

public class BrigItem extends SloopItem {

    public BrigItem(Properties properties) {
        super(properties);
    }

    @Override
    protected SloopEntity createShipEntity(Level level, double x, double y, double z) {
        return new BrigEntity(level, x, y, z);
    }

    @Override
    protected String getDescTranslationKey() {
        return "item.currents_of_trade.brig.desc";
    }
}
