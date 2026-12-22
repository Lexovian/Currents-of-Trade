package com.lexovian.currentsoftrade.item;

import com.lexovian.currentsoftrade.entity.GalleonEntity;
import com.lexovian.currentsoftrade.entity.SloopEntity;
import net.minecraft.world.level.Level;

public class GalleonItem extends SloopItem {

    public GalleonItem(Properties properties) {
        super(properties);
    }

    @Override
    protected SloopEntity createShipEntity(Level level, double x, double y, double z) {
        return new GalleonEntity(level, x, y, z);
    }

    @Override
    protected String getDescTranslationKey() {
        return "item.currents_of_trade.galleon.desc";
    }
}
