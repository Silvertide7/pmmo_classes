package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;

/**
 * One class grant item shown in the creative tab, which sets the chosen class to {@code level}.
 *
 * @param name           a translation key or plain text, so several levels can share a texture and differ by name
 * @param color          a PMMO Skill Books Color name; with rank and textureType it picks the item texture
 * @param rank           a PMMO Skill Books Rank name
 * @param experienceCost the experience levels the player pays to use the item
 * @param textureType    a PMMO Skill Books TextureType name
 */
public record Insignia(String name, int level, String color, String rank, int experienceCost, String textureType) {
    public static final Codec<Insignia> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("name").forGetter(Insignia::name),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("level", 1).forGetter(Insignia::level),
            Codec.STRING.fieldOf("color").forGetter(Insignia::color),
            Codec.STRING.optionalFieldOf("rank", "plain").forGetter(Insignia::rank),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("experience_cost", 0).forGetter(Insignia::experienceCost),
            Codec.STRING.optionalFieldOf("texture_type", "insignia").forGetter(Insignia::textureType)
    ).apply(instance, Insignia::new));
}
