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
     * @param group            the id of the group whose insignias grant this class
     * @param icon             the texture shown on the manage classes screen
     * @param levelIcons       textures that replace the icon from a given class level upward
     * @param subclassInsignia the item that grants this class's subclasses, if it should have one
     */
    public record Definition(ResourceLocation group, Optional<ResourceLocation> icon, Map<Integer, ResourceLocation> levelIcons, Optional<Insignia> subclassInsignia) {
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
                ResourceLocation.CODEC.optionalFieldOf("icon").forGetter(Definition::icon),
                Codec.unboundedMap(LEVEL_AS_JSON_KEY, ResourceLocation.CODEC).optionalFieldOf("level_icons", Map.of()).forGetter(Definition::levelIcons),
                Insignia.CODEC.optionalFieldOf("subclass_insignia").forGetter(Definition::subclassInsignia)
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
