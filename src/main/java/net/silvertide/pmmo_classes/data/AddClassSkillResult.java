package net.silvertide.pmmo_classes.data;

import net.minecraft.network.chat.Component;

/**
 * Whether a player may gain a class, and if not, the message that tells them why.
 */
public record AddClassSkillResult(boolean success, Component message) {
    private static final String REFUSAL_KEY_PREFIX = "pmmo_classes.use_class_grant.message.";
    private static final AddClassSkillResult ALLOWED = new AddClassSkillResult(true, Component.empty());

    public static AddClassSkillResult allowed() {
        return ALLOWED;
    }

    public static AddClassSkillResult refused(String messageKey, Object... messageArguments) {
        return new AddClassSkillResult(false, Component.translatable(REFUSAL_KEY_PREFIX + messageKey, messageArguments));
    }
}
