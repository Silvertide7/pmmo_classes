package net.silvertide.pmmo_classes.network.client_packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.client.network.ClientPayloadHandler;
import org.jetbrains.annotations.NotNull;

/**
 * Tells the client that the server removed one of the player's classes, so an open manage classes
 * screen can show the change. It carries no data: the skills themselves are synced by PMMO.
 */
public record CB_ClassRemoved() implements CustomPacketPayload {
    public static final CB_ClassRemoved INSTANCE = new CB_ClassRemoved();
    public static final Type<CB_ClassRemoved> TYPE = new Type<>(PMMOClasses.id("cb_class_removed"));
    public static final StreamCodec<FriendlyByteBuf, CB_ClassRemoved> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    public static void handle(CB_ClassRemoved packet, IPayloadContext ctx) {
        ctx.enqueueWork(ClientPayloadHandler::onClassRemoved);
    }

    @Override
    public @NotNull Type<CB_ClassRemoved> type() { return TYPE; }
}
