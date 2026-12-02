package net.silvertide.pmmo_classes.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_skill_books.data.Color;
import net.silvertide.pmmo_skill_books.data.EnumNames;
import net.silvertide.pmmo_skill_books.data.Rank;
import net.silvertide.pmmo_skill_books.data.TextureType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Finds class definitions that load fine but can never work as written, such as a subclass whose
 * parent does not exist. These are reported as warnings because they are the pack author's to fix.
 */
public final class ClassDatapackValidator {
    private ClassDatapackValidator() {}

    private static final Pattern HEX_COLOR = Pattern.compile("#[0-9a-fA-F]{6}");

    /** One sentence per problem. Empty when the loaded datapacks are consistent. */
    public static List<String> findProblems(HolderLookup.Provider registries) {
        List<String> problems = new ArrayList<>();
        checkItemLooks(registries, problems);
        checkReferences(registries, problems);
        checkSkillNamesAreUnique(registries, problems);
        return problems;
    }

    // PMMO Skill Books quietly shows a different look for values it does not know, so point them out here.
    private static void checkItemLooks(HolderLookup.Provider registries, List<String> problems) {
        ClassUtil.primaryClasses(registries).forEach(primaryClass ->
                checkColor("Class " + primaryClass.id(), primaryClass.definition().color(), problems));

        ClassUtil.groups(registries).forEach(group -> {
            String owner = "group " + group.key().location();
            checkLadder(owner, "class_insignias", group.value().classInsignias(), problems);
            checkLadder(owner, "group_insignias", group.value().groupInsignias(), problems);
            group.value().subclassInsignia().ifPresent(insignia -> checkInsignia(owner + " subclass_insignia", insignia, problems));
        });
    }

    private static void checkLadder(String owner, String listName, List<Insignia> insignias, List<String> problems) {
        Set<Integer> levelsSeen = new HashSet<>();
        for (Insignia insignia : insignias) {
            checkInsignia(owner + " " + listName + " level " + insignia.level(), insignia, problems);
            if (!levelsSeen.add(insignia.level())) {
                problems.add("The " + listName + " of " + owner + " has level " + insignia.level() + " twice; loot tables only ever get the first.");
            }
        }
    }

    private static void checkInsignia(String label, Insignia insignia, List<String> problems) {
        checkColor("Insignia " + label, insignia.color(), problems);
        if (EnumNames.parse(Rank.class, insignia.rank()).isEmpty()) {
            problems.add("Insignia " + label + " has the unknown rank \"" + insignia.rank() + "\".");
        }
        if (EnumNames.parse(TextureType.class, insignia.textureType()).isEmpty()) {
            problems.add("Insignia " + label + " has the unknown texture_type \"" + insignia.textureType() + "\".");
        }
    }

    private static void checkColor(String label, Optional<String> color, List<String> problems) {
        color.filter(value -> !HEX_COLOR.matcher(value).matches() && EnumNames.parse(Color.class, value).isEmpty())
                .ifPresent(value -> problems.add(label + " has the color \"" + value + "\", which is neither a PMMO Skill Books color name nor a hex color like \"#c77dff\"."));
    }

    private static void checkReferences(HolderLookup.Provider registries, List<String> problems) {
        Set<ResourceLocation> groupIds = ClassUtil.groups(registries).map(group -> group.key().location()).collect(Collectors.toSet());
        Set<ResourceLocation> primaryClassIds = ClassUtil.primaryClasses(registries).map(PrimaryClassSkill::id).collect(Collectors.toSet());

        ClassUtil.primaryClasses(registries)
                .filter(primaryClass -> !groupIds.contains(primaryClass.definition().group()))
                .forEach(primaryClass -> problems.add("Class " + primaryClass.id() + " uses the unknown group " + primaryClass.definition().group() + ", so no item grants it."));

        ClassUtil.subClasses(registries)
                .filter(subClass -> !primaryClassIds.contains(subClass.parent()))
                .forEach(subClass -> problems.add("Subclass " + subClass.id() + " has the unknown parent class " + subClass.parent() + "."));

        Map<Set<ResourceLocation>, List<ResourceLocation>> ascendedClassIdsByParents = new LinkedHashMap<>();
        ClassUtil.ascendedClasses(registries).forEach(ascendedClass -> {
            Set<ResourceLocation> parentPair = new HashSet<>(ascendedClass.parents());
            if (parentPair.size() != 2 || !primaryClassIds.containsAll(parentPair)) {
                problems.add("Ascended class " + ascendedClass.id() + " needs two different known parent classes but has " + ascendedClass.parents() + ".");
            } else {
                ascendedClassIdsByParents.computeIfAbsent(parentPair, pair -> new ArrayList<>()).add(ascendedClass.id());
            }
        });
        ascendedClassIdsByParents.forEach((parentPair, ascendedClassIds) -> {
            if (ascendedClassIds.size() < 2) return;
            ascendedClassIds.sort(Comparator.naturalOrder());
            problems.add("Ascended classes " + ascendedClassIds + " share the parents " + parentPair + "; only " + ascendedClassIds.getLast() + " is granted, since the last id wins.");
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
}
