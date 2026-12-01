package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * A class granted automatically for holding two specific primary classes at a high enough level.
 * It is only ever level 1, and a player holds at most one.
 */
public record AscendedClassSkill(ResourceLocation id, Definition definition) implements IClassSkill {

    /** The contents of an ascended class datapack file. */
    public record Definition(List<ResourceLocation> parents) {
        public static final Codec<Definition> CODEC = ResourceLocation.CODEC.listOf(2, 2).fieldOf("parents").codec()
                .xmap(Definition::new, Definition::parents);
    }

    /** The ids of the two primary classes that earn this ascended class. */
    public List<ResourceLocation> parents() {
        return definition.parents();
    }

    public boolean isEarnedBy(PrimaryClassSkill first, PrimaryClassSkill second) {
        return !first.id().equals(second.id()) && requires(first) && requires(second);
    }

    public boolean requires(PrimaryClassSkill primaryClass) {
        return parents().contains(primaryClass.id());
    }
}
