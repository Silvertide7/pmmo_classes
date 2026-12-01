package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;

import java.util.List;

/**
 * A set of primary classes that share insignias. Each insignia lets the player pick any class in the group.
 */
public record ClassGroup(List<Insignia> insignias) {
    public static final Codec<ClassGroup> CODEC = Insignia.CODEC.listOf().fieldOf("insignias").codec()
            .xmap(ClassGroup::new, ClassGroup::insignias);
}
