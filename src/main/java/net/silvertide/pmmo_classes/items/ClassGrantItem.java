package net.silvertide.pmmo_classes.items;

import net.silvertide.pmmo_skill_books.items.SkillGrantItem;

/**
 * The item every generated insignia is made from. It behaves exactly like a PMMO Skill Books grant
 * item; the class rules are enforced for every grant item in {@code ModEvents.onSkillGrantPre}.
 * It is kept as its own item so recipes and loot can name it and existing worlds keep their insignias.
 */
public class ClassGrantItem extends SkillGrantItem {
}
