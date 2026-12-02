package net.silvertide.pmmo_classes.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Optional;

/**
 * A set of primary classes that share how their class grant items are generated.
 *
 * @param classInsignias   one item per class in the group for each entry, offering only that class
 * @param subclassInsignia one item per class in the group, offering that class's subclasses
 * @param groupInsignias   one item for each entry, offering every class in the group
 */
public record ClassGroup(List<Insignia> classInsignias, Optional<Insignia> subclassInsignia, List<Insignia> groupInsignias) {
    public static final Codec<ClassGroup> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Insignia.CODEC.listOf().optionalFieldOf("class_insignias", List.of()).forGetter(ClassGroup::classInsignias),
            Insignia.CODEC.optionalFieldOf("subclass_insignia").forGetter(ClassGroup::subclassInsignia),
            Insignia.CODEC.listOf().optionalFieldOf("group_insignias", List.of()).forGetter(ClassGroup::groupInsignias)
    ).apply(instance, ClassGroup::new));
}
