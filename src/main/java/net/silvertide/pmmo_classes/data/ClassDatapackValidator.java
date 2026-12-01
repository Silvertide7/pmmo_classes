package net.silvertide.pmmo_classes.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_skill_books.data.Color;
import net.silvertide.pmmo_skill_books.data.Rank;
import net.silvertide.pmmo_skill_books.data.TextureType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Finds class definitions that load fine but can never work as written, such as a subclass whose
 * parent does not exist. These are reported as warnings because they are the pack author's to fix.
 */
public final class ClassDatapackValidator {
    private ClassDatapackValidator() {}

    // The colours PMMO Skill Books has item textures for. Plain insignias exist in every colour.
    private static final Set<String> RANKED_INSIGNIA_COLORS = Set.of("teal", "white", "red", "purple");
    private static final Set<String> SKILL_BOOK_COLORS = Set.of("green", "blue", "black", "purple");

    /** One sentence per problem. Empty when the loaded datapacks are consistent. */
    public static List<String> findProblems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        checkInsignias(registries, problems);
        checkReferences(registries, problems);
        checkSkillNamesAreUnique(registries, problems);
        return problems;
    }

    private static void checkInsignias(HolderLookup.Provider registries, List<String> problems) {
        ClassUtil.groups(registries).forEach(group ->
                group.value().insignias().forEach(insignia -> checkInsignia("group " + group.key().location(), insignia, problems)));

        ClassUtil.primaryClasses(registries).forEach(primaryClass ->
                primaryClass.definition().subclassInsignia().ifPresent(insignia -> checkInsignia("class " + primaryClass.id(), insignia, problems)));
    }

    // Skill Books quietly shows a blue plain skill book for values it does not know, so point them out here.
    private static void checkInsignia(String owner, Insignia insignia, List<String> problems) {
        String insigniaLabel = "Insignia \"" + insignia.name() + "\" of " + owner;
        boolean isKnownColor = isEnumValue(Color.class, insignia.color());

        if (!isKnownColor) {
            problems.add(insigniaLabel + " has the unknown color \"" + insignia.color() + "\".");
        }
        if (!isEnumValue(Rank.class, insignia.rank())) {
            problems.add(insigniaLabel + " has the unknown rank \"" + insignia.rank() + "\".");
        }
        if (!isEnumValue(TextureType.class, insignia.textureType())) {
            problems.add(insigniaLabel + " has the unknown texture_type \"" + insignia.textureType() + "\".");
        }
        if (isKnownColor && !hasTexture(insignia)) {
            problems.add(insigniaLabel + " uses a color, rank and texture_type that PMMO Skill Books has no texture for, so it will show a different one.");
        }
    }

    private static boolean hasTexture(Insignia insignia) {
        String color = insignia.color().toLowerCase(Locale.ROOT);
        if (insignia.textureType().equalsIgnoreCase(TextureType.SKILLBOOK.name())) {
            return SKILL_BOOK_COLORS.contains(color);
        }
        return insignia.rank().equalsIgnoreCase(Rank.PLAIN.name()) || RANKED_INSIGNIA_COLORS.contains(color);
    }

    private static void checkReferences(HolderLookup.Provider registries, List<String> problems) {
        Set<ResourceLocation> groupIds = ClassUtil.groups(registries).map(group -> group.key().location()).collect(Collectors.toSet());
        Set<ResourceLocation> primaryClassIds = ClassUtil.primaryClasses(registries).map(PrimaryClassSkill::id).collect(Collectors.toSet());

        ClassUtil.primaryClasses(registries)
                .filter(primaryClass -> !groupIds.contains(primaryClass.definition().group()))
                .forEach(primaryClass -> problems.add("Class " + primaryClass.id() + " uses the unknown group " + primaryClass.definition().group() + ", so no insignia grants it."));

        ClassUtil.subClasses(registries)
                .filter(subClass -> !primaryClassIds.contains(subClass.parent()))
                .forEach(subClass -> problems.add("Subclass " + subClass.id() + " has the unknown parent class " + subClass.parent() + "."));

        Set<Set<ResourceLocation>> parentPairsSeen = new HashSet<>();
        ClassUtil.ascendedClasses(registries).forEach(ascendedClass -> {
            Set<ResourceLocation> parentPair = new HashSet<>(ascendedClass.parents());
            if (parentPair.size() != 2 || !primaryClassIds.containsAll(parentPair)) {
                problems.add("Ascended class " + ascendedClass.id() + " needs two different known parent classes but has " + ascendedClass.parents() + ".");
            } else if (!parentPairsSeen.add(parentPair)) {
                problems.add("Ascended class " + ascendedClass.id() + " shares the parents " + ascendedClass.parents() + " with another ascended class; only one of them will be granted.");
            }
        });
    }

    // Two files in different namespaces or registries with the same name would be the same PMMO skill.
    private static void checkSkillNamesAreUnique(HolderLookup.Provider registries, List<String> problems) {
        Set<String> skillNamesSeen = new HashSet<>();
        Stream.<IClassSkill>concat(
                Stream.concat(ClassUtil.primaryClasses(registries), ClassUtil.subClasses(registries)),
                ClassUtil.ascendedClasses(registries)
        ).forEach(classSkill -> {
            if (!skillNamesSeen.add(classSkill.getSkillName())) {
                problems.add("The skill name \"" + classSkill.getSkillName() + "\" is used by more than one class (" + classSkill.id() + " is one of them); only one will be recognised.");
            }
        });
    }

    private static <E extends Enum<E>> boolean isEnumValue(Class<E> enumClass, String name) {
        return Arrays.stream(enumClass.getEnumConstants()).anyMatch(value -> value.name().equalsIgnoreCase(name));
    }
}
