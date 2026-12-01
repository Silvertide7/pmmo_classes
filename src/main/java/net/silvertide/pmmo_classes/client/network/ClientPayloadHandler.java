package net.silvertide.pmmo_classes.client.network;

import net.minecraft.client.Minecraft;
import net.silvertide.pmmo_classes.gui.ManageClassesScreen;

/**
 * What the client does when a packet arrives. Kept apart from the packet records so that a
 * dedicated server, which loads those records, never touches client-only classes.
 */
public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    public static void onClassRemoved() {
        if (Minecraft.getInstance().screen instanceof ManageClassesScreen manageClassesScreen) {
            manageClassesScreen.refreshClassCards();
        }
    }
}
