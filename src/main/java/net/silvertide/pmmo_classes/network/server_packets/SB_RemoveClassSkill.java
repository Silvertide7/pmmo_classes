package net.silvertide.pmmo_classes.network.server_packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.network.client_packets.CB_ClassRemoved;
import net.silvertide.pmmo_classes.utils.PMMOUtil;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Sent when a player confirms giving up a primary class on the manage classes screen.
 *
 * @param skill the PMMO skill of the primary class to remove
 */
public record SB_RemoveClassSkill(String skill) implements CustomPacketPayload {
    public static final Type<SB_RemoveClassSkill> TYPE = new Type<>(PMMOClasses.id("sb_remove_class_skill"));
    public static final StreamCodec<FriendlyByteBuf, SB_RemoveClassSkill> STREAM_CODEC = StreamCodec
            .composite(ByteBufCodecs.STRING_UTF8, SB_RemoveClassSkill::skill, SB_RemoveClassSkill::new);

    public static void handle(SB_RemoveClassSkill packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer serverPlayer)) return;

            // The profile only returns classes the player really holds, so a made-up skill name removes nothing.
            List<IClassSkill> classesLost = new PlayerClassProfile(serverPlayer).getClassesLostWith(packet.skill());
            if (classesLost.isEmpty()) return;

            PMMOUtil.deleteSkills(serverPlayer, classesLost.stream().map(IClassSkill::getSkillName).toList());
            PacketDistributor.sendToPlayer(serverPlayer, CB_ClassRemoved.INSTANCE);

            Component classNames = ComponentUtils.formatList(classesLost.stream().map(IClassSkill::getDisplayName).toList(), Component.literal(", "));
            serverPlayer.sendSystemMessage(Component.translatable("pmmo_classes.message.remove_classes", ComponentUtils.wrapInSquareBrackets(classNames)));
        });
    }

    @Override
    public @NotNull Type<SB_RemoveClassSkill> type() { return TYPE; }
}
