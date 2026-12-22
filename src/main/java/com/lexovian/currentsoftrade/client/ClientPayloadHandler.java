package com.lexovian.currentsoftrade.client;

import com.lexovian.currentsoftrade.client.gui.PortExchangeScreen;
import com.lexovian.currentsoftrade.world.inventory.PortExchangeMenu;
import net.minecraft.client.Minecraft;

/**
 * Client-only network payload handlers isolated from {@code ModPayloads}
 * so dedicated servers never load client GUI or {@link Minecraft} classes.
 */
public final class ClientPayloadHandler {

    private ClientPayloadHandler() {}

    public static void handlePortExchangeSync(PortExchangeMenu.SyncSnapshot snapshot) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof PortExchangeMenu menu) {
            menu.applySnapshot(snapshot);
            if (mc.screen instanceof PortExchangeScreen scr) {
                scr.onServerSynced();
            }
        }
    }
}
