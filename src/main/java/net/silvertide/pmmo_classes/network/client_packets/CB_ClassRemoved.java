package net.silvertide.pmmo_classes.network.client_packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.silvertide.pmmo_classes.client.network.ClientPayloadHandler;

import java.util.function.Supplier;

/**
 * Tells the client that the server removed one of the player's classes, so an open manage classes
 * screen can show the change. It carries no data: the skills themselves are synced by PMMO.
 */
public record CB_ClassRemoved() {
    public static final CB_ClassRemoved INSTANCE = new CB_ClassRemoved();

    public static CB_ClassRemoved decode(FriendlyByteBuf buffer) {
        return INSTANCE;
    }

    public void encode(FriendlyByteBuf buffer) {
    }

    public static void handle(CB_ClassRemoved packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientPayloadHandler::onClassRemoved));
        context.setPacketHandled(true);
    }
}
