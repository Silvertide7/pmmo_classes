package net.silvertide.pmmo_classes.data;

import net.minecraft.network.chat.Component;

/**
 * Whether a player may gain a class, with the message to show them either way.
 */
public record AddClassSkillResult(boolean success, Component message) {
    private static final String MESSAGE_KEY_PREFIX = "pmmo_classes.use_class_grant.message.";

    public static AddClassSkillResult success(String messageKey, Object... messageArguments) {
        return new AddClassSkillResult(true, Component.translatable(MESSAGE_KEY_PREFIX + messageKey, messageArguments));
    }

    public static AddClassSkillResult failure(String messageKey, Object... messageArguments) {
        return new AddClassSkillResult(false, Component.translatable(MESSAGE_KEY_PREFIX + messageKey, messageArguments));
    }
}
