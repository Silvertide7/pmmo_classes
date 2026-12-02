package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;

import java.util.Optional;

/**
 * How one generated class grant item looks and what it costs. The classes it offers come from where
 * it is defined (see {@link ClassGroup}); the item always sets the chosen class to {@code level}.
 *
 * @param name           a translation key or plain text; "%1$s" is replaced by the class or group name and "%2$s" by the level
 * @param color          a PMMO Skill Books color name or a hex color like "#c77dff"; falls back to the class's color
 * @param rank           a PMMO Skill Books rank name, which picks the trim of the texture
 * @param experienceCost the experience levels the player pays to use the item
 * @param textureType    "insignia" or "skillbook"
 */
public record Insignia(Optional<String> name, int level, Optional<String> color, String rank, int experienceCost, String textureType) {
    public static final Codec<Insignia> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("name").forGetter(Insignia::name),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("level", 1).forGetter(Insignia::level),
            Codec.STRING.optionalFieldOf("color").forGetter(Insignia::color),
            Codec.STRING.optionalFieldOf("rank", "plain").forGetter(Insignia::rank),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("experience_cost", 0).forGetter(Insignia::experienceCost),
            Codec.STRING.optionalFieldOf("texture_type", "insignia").forGetter(Insignia::textureType)
    ).apply(instance, Insignia::new));
}
