package net.silvertide.pmmo_classes.network;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.network.client_packets.CB_ClassRemoved;
import net.silvertide.pmmo_classes.network.server_packets.SB_RemoveClassSkill;

public final class PacketHandler {
    private PacketHandler() {}

    private static final String PROTOCOL_VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(PMMOClasses.id("main"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(PROTOCOL_VERSION::equals)
            .serverAcceptedVersions(PROTOCOL_VERSION::equals)
            .simpleChannel();

    public static void register() {
        int packetId = 0;
        CHANNEL.messageBuilder(CB_ClassRemoved.class, packetId++, NetworkDirection.PLAY_TO_CLIENT)
                .decoder(CB_ClassRemoved::decode)
                .encoder(CB_ClassRemoved::encode)
                .consumerMainThread(CB_ClassRemoved::handle)
                .add();
        CHANNEL.messageBuilder(SB_RemoveClassSkill.class, packetId++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(SB_RemoveClassSkill::decode)
                .encoder(SB_RemoveClassSkill::encode)
                .consumerMainThread(SB_RemoveClassSkill::handle)
                .add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }

    public static void sendToPlayer(ServerPlayer player, Object message) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), message);
    }
}
