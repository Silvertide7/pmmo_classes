package net.silvertide.pmmo_classes.items;

import harmonised.pmmo.api.APIUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.silvertide.pmmo_classes.data.AddClassSkillResult;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_skill_books.data.ApplicationType;
import net.silvertide.pmmo_skill_books.items.SkillGrantItem;

/**
 * A PMMO Skill Books grant item that only works when the class rules allow it. Every insignia is
 * this one item; which class skills it offers is stored on the stack by Skill Books.
 */
public class ClassGrantItem extends SkillGrantItem {

    @Override
    public void applyEffects(String skill, ApplicationType applicationType, Long applicationValue, int experienceCost, ServerPlayer serverPlayer, ItemStack stack) {
        PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);

        // The rules judge the level the class would end up at. Raw xp could land on any level, so it is never allowed.
        AddClassSkillResult result = switch (applicationType) {
            case SET -> classProfile.canAddClassSkill(skill, applicationValue);
            case LEVEL -> classProfile.canAddClassSkill(skill, APIUtils.getLevel(skill, serverPlayer) + applicationValue);
            case XP -> AddClassSkillResult.failure("fall_through");
        };

        if (result.success()) {
            super.applyEffects(skill, applicationType, applicationValue, experienceCost, serverPlayer, stack);
        }
        boolean showAboveHotbar = true;
        serverPlayer.displayClientMessage(result.message(), showAboveHotbar);
    }
}
