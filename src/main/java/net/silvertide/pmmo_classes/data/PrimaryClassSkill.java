package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;

/**
 * A class a player levels up, such as wizard. Players hold up to numClassesAllowed of these.
 */
public record PrimaryClassSkill(ResourceLocation id, Definition definition) implements IClassSkill {

    /**
     * The contents of a class datapack file.
     *
     * @param group      the id of the group that decides which items grant this class
     * @param color      the color of this class's items unless an insignia sets its own: a PMMO Skill Books color name or a hex color like "#c77dff"
     * @param icon       the texture shown on the manage classes screen
     * @param levelIcons textures that replace the icon from a given class level upward
     */
    public record Definition(ResourceLocation group, Optional<String> color, Optional<ResourceLocation> icon, Map<Integer, ResourceLocation> levelIcons) {
        // JSON object keys are always strings, so a level written as "2" has to be read back as a number.
        private static final Codec<Integer> LEVEL_AS_JSON_KEY = Codec.STRING.comapFlatMap(key -> {
            try {
                return DataResult.success(Integer.parseInt(key));
            } catch (NumberFormatException e) {
                return DataResult.error(() -> "Not a level: " + key);
            }
        }, String::valueOf);

        public static final Codec<Definition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("group").forGetter(Definition::group),
                Codec.STRING.optionalFieldOf("color").forGetter(Definition::color),
                ResourceLocation.CODEC.optionalFieldOf("icon").forGetter(Definition::icon),
                Codec.unboundedMap(LEVEL_AS_JSON_KEY, ResourceLocation.CODEC).optionalFieldOf("level_icons", Map.of()).forGetter(Definition::levelIcons)
        ).apply(instance, Definition::new));
    }

    /** The texture for the highest level_icons entry at or below the level, otherwise the base icon. */
    public Optional<ResourceLocation> getIcon(long level) {
        return definition.levelIcons().entrySet().stream()
                .filter(levelIcon -> levelIcon.getKey() <= level)
                .max(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .or(definition::icon);
    }
}
