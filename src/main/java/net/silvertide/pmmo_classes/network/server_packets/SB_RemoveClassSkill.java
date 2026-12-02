package net.silvertide.pmmo_classes.network.server_packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.silvertide.pmmo_classes.network.PacketHandler;
import net.minecraftforge.network.NetworkEvent;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.network.client_packets.CB_ClassRemoved;
import net.silvertide.pmmo_classes.utils.PMMOUtil;

import java.util.List;
import java.util.function.Supplier;

/**
 * Sent when a player confirms giving up a primary class on the manage classes screen.
 *
 * @param skill the PMMO skill of the primary class to remove
 */
public record SB_RemoveClassSkill(String skill) {

    public static SB_RemoveClassSkill decode(FriendlyByteBuf buffer) {
        return new SB_RemoveClassSkill(buffer.readUtf());
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeUtf(skill);
    }

    public static void handle(SB_RemoveClassSkill packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer serverPlayer = context.getSender();
            if (serverPlayer == null) return;

            // The profile only returns classes the player really holds, so a made-up skill name removes nothing.
            List<IClassSkill> classesLost = new PlayerClassProfile(serverPlayer).getClassesLostWith(packet.skill());
            if (classesLost.isEmpty()) return;

            PMMOUtil.deleteSkills(serverPlayer, classesLost.stream().map(IClassSkill::getSkillName).toList());
            PacketHandler.sendToPlayer(serverPlayer, CB_ClassRemoved.INSTANCE);

            Component classNames = ComponentUtils.formatList(classesLost.stream().map(IClassSkill::getDisplayName).toList(), Component.literal(", "));
            serverPlayer.sendSystemMessage(Component.translatable("pmmo_classes.message.remove_classes", ComponentUtils.wrapInSquareBrackets(classNames)));
        });
        context.setPacketHandled(true);
    }
}
