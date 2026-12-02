package net.silvertide.pmmo_classes.utils;

import harmonised.pmmo.core.Core;
import harmonised.pmmo.core.IDataStorage;
import harmonised.pmmo.network.Networking;
import harmonised.pmmo.network.clientpackets.CP_SyncData_ClearXp;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.LogicalSide;

import java.util.List;

public final class PMMOUtil {
    private PMMOUtil() {}

    /** Removes the skills from the player entirely, on the server and on their client. */
    public static void deleteSkills(ServerPlayer serverPlayer, List<String> skills) {
        IDataStorage pmmoData = Core.get(LogicalSide.SERVER).getData();
        skills.forEach(skill -> {
            pmmoData.setXpRaw(serverPlayer.getUUID(), skill, 0L);
            pmmoData.getXpMap(serverPlayer.getUUID()).remove(skill);
            Networking.sendToClient(new CP_SyncData_ClearXp(skill), serverPlayer);
        });
    }
}
