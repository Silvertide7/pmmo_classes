package net.silvertide.pmmo_classes.items;

import com.google.gson.JsonParseException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_skill_books.items.SkillGrantItem;
import org.jetbrains.annotations.NotNull;

/**
 * The item every generated insignia is made from. It behaves exactly like a PMMO Skill Books grant
 * item; the class rules are enforced for every grant item in {@code ModEvents.onSkillGrantPre}.
 * It is kept as its own item so recipes and loot can name it and existing worlds keep their insignias.
 *
 * <p>Generated insignias store their name as a text component in the "pmmo_classes" tag, so it can
 * include the class name and translate on each client. Insignias without one use Skill Books' name.
 */
public class ClassGrantItem extends SkillGrantItem {
    private static final String NAME_TAG = "name";

    public static void setName(ItemStack stack, Component name) {
        stack.getOrCreateTagElement(PMMOClasses.MOD_ID).putString(NAME_TAG, Component.Serializer.toJson(name));
    }

    @Override
    public @NotNull Component getName(@NotNull ItemStack stack) {
        CompoundTag modTag = stack.getTagElement(PMMOClasses.MOD_ID);
        if (modTag != null && modTag.contains(NAME_TAG, Tag.TAG_STRING)) {
            try {
                Component name = Component.Serializer.fromJson(modTag.getString(NAME_TAG));
                if (name != null) return name;
            } catch (JsonParseException invalidName) {
                return super.getName(stack);
            }
        }
        return super.getName(stack);
    }
}
