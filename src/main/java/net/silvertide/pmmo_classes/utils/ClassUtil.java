package net.silvertide.pmmo_classes.utils;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.silvertide.pmmo_classes.data.AscendedClassSkill;
import net.silvertide.pmmo_classes.data.ClassGroup;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.data.SubClassSkill;
import net.silvertide.pmmo_classes.registry.ClassRegistries;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Finds the classes defined by the loaded datapacks, by PMMO skill name or by relationship.
 */
public final class ClassUtil {
    private ClassUtil() {}

    public static Stream<Holder.Reference<ClassGroup>> groups(HolderLookup.Provider registries) {
        return registries.lookup(ClassRegistries.GROUPS).stream().flatMap(HolderLookup::listElements);
    }

    public static Stream<PrimaryClassSkill> primaryClasses(HolderLookup.Provider registries) {
        return classesIn(registries, ClassRegistries.PRIMARY_CLASSES, PrimaryClassSkill::new);
    }

    public static Stream<SubClassSkill> subClasses(HolderLookup.Provider registries) {
        return classesIn(registries, ClassRegistries.SUB_CLASSES, SubClassSkill::new);
    }

    public static Stream<AscendedClassSkill> ascendedClasses(HolderLookup.Provider registries) {
        return classesIn(registries, ClassRegistries.ASCENDED_CLASSES, AscendedClassSkill::new);
    }

    public static Optional<PrimaryClassSkill> getPrimaryClass(HolderLookup.Provider registries, String skill) {
        return findBySkill(primaryClasses(registries), skill);
    }

    public static Optional<PrimaryClassSkill> getPrimaryClass(HolderLookup.Provider registries, ResourceLocation classId) {
        return primaryClasses(registries).filter(primaryClass -> primaryClass.id().equals(classId)).findFirst();
    }

    public static Optional<SubClassSkill> getSubClass(HolderLookup.Provider registries, String skill) {
        return findBySkill(subClasses(registries), skill);
    }

    public static Optional<AscendedClassSkill> getAscendedClass(HolderLookup.Provider registries, String skill) {
        return findBySkill(ascendedClasses(registries), skill);
    }

    /** The class of any type that the PMMO skill stands for, if it is a class at all. */
    public static Optional<IClassSkill> getClassSkill(HolderLookup.Provider registries, String skill) {
        return getPrimaryClass(registries, skill).<IClassSkill>map(primaryClass -> primaryClass)
                .or(() -> getSubClass(registries, skill))
                .or(() -> getAscendedClass(registries, skill));
    }

    /**
     * The ascended class earned by holding both of these primary classes, if a datapack defines one. If several
     * share the pair, the one with the last id wins.
     */
    public static Optional<AscendedClassSkill> getAscendedClass(HolderLookup.Provider registries, PrimaryClassSkill first, PrimaryClassSkill second) {
        return ascendedClasses(registries).filter(ascendedClass -> ascendedClass.isEarnedBy(first, second)).max(Comparator.comparing(AscendedClassSkill::id));
    }

    /**
     * The name PMMO shows for a skill. Without a "pmmo.&lt;skill&gt;" translation it falls back to the skill
     * name in title case ("storm_herald" becomes "Storm Herald"), so a class works without a resource pack.
     */
    public static Component skillDisplayName(String skill) {
        return Component.translatableWithFallback("pmmo." + skill, toTitleCase(skill));
    }

    /** A group's name from "pmmo_classes.group.&lt;name&gt;", falling back to the name in title case. */
    public static Component groupDisplayName(ResourceLocation groupId) {
        return Component.translatableWithFallback("pmmo_classes.group." + groupId.getPath(), toTitleCase(groupId.getPath()));
    }

    private static String toTitleCase(String name) {
        return Arrays.stream(name.split("[_/]"))
                .filter(word -> !word.isEmpty())
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining(" "));
    }

    // ponytail: every lookup is a linear scan of a registry, add a skill -> class cache if packs reach thousands of classes.
    private static <D, C> Stream<C> classesIn(HolderLookup.Provider registries, ResourceKey<Registry<D>> registryKey, BiFunction<ResourceLocation, D, C> toClass) {
        return registries.lookup(registryKey).stream()
                .flatMap(HolderLookup::listElements)
                .map(definition -> toClass.apply(definition.key().location(), definition.value()));
    }

    private static <C extends IClassSkill> Optional<C> findBySkill(Stream<C> classes, String skill) {
        return classes.filter(classSkill -> classSkill.getSkillName().equals(skill)).findFirst();
    }
}
