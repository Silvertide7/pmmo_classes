package net.silvertide.pmmo_classes.data;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.pmmo_classes.utils.ClassUtil;

/**
 * A class of any type. Every class is a PMMO skill: holding the skill is what makes a player that class.
 */
public interface IClassSkill {
    /** The id of the datapack file that defines this class. */
    ResourceLocation id();

    /** The PMMO skill, which is the file name: data/&lt;any namespace&gt;/pmmo_classes/class/wizard.json is the skill "wizard". */
    default String getSkillName() {
        return id().getPath();
    }

    default Component getDisplayName() {
        return ClassUtil.skillDisplayName(getSkillName());
    }
}
