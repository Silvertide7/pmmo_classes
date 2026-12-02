package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

/**
 * A specialization of one primary class, such as evocation for wizard. It is only ever level 1,
 * and a player holds at most one per primary class.
 */
public record SubClassSkill(ResourceLocation id, Definition definition) implements IClassSkill {

    /** The contents of a subclass datapack file. */
    public record Definition(ResourceLocation parent) {
        public static final Codec<Definition> CODEC = ResourceLocation.CODEC.fieldOf("parent").codec()
                .xmap(Definition::new, Definition::parent);
    }

    /** The id of the primary class this subclass belongs to. */
    public ResourceLocation parent() {
        return definition.parent();
    }
}
