package net.silvertide.pmmo_classes.items;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.silvertide.pmmo_classes.data.ClassGroup;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.Insignia;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.registry.ItemRegistry;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_skill_books.data.ApplicationType;
import net.silvertide.pmmo_skill_books.data.Color;
import net.silvertide.pmmo_skill_books.data.EnumNames;
import net.silvertide.pmmo_skill_books.data.Rank;
import net.silvertide.pmmo_skill_books.data.SkillGrantData;
import net.silvertide.pmmo_skill_books.data.TextureType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Builds class grant items from the class datapacks, so nobody has to write PMMO Skill Books item
 * data by hand. Every item sets the chosen class to a level, and only ever offers classes that
 * belong together: one class, the subclasses of one class, or the classes of one group.
 */
public final class InsigniaFactory {
    private InsigniaFactory() {}

    private static final String DEFAULT_LEVELED_NAME = "pmmo_classes.insignia.level";
    private static final String DEFAULT_SUBCLASS_NAME = "pmmo_classes.insignia.subclass";
    private static final String FALLBACK_COLOR = "blue";

    /** The item for this level from the class's group, offering only that class. */
    public static Optional<ItemStack> createClassInsignia(HolderLookup.Provider registries, ResourceLocation classId, int level) {
        return ClassUtil.getPrimaryClass(registries, classId).flatMap(primaryClass ->
                findGroup(registries, primaryClass.definition().group()).flatMap(group -> findLevel(group.value().classInsignias(), level))
                        .map(insignia -> buildClassInsignia(primaryClass, insignia)));
    }

    /** The item that offers this class's subclasses, if its group defines one and the class has subclasses. */
    public static Optional<ItemStack> createSubclassInsignia(HolderLookup.Provider registries, ResourceLocation classId) {
        return ClassUtil.getPrimaryClass(registries, classId).flatMap(primaryClass ->
                findGroup(registries, primaryClass.definition().group()).flatMap(group -> group.value().subclassInsignia())
                        .flatMap(insignia -> buildSubclassInsignia(registries, primaryClass, insignia)));
    }

    /** The item for this level that offers every class in the group. */
    public static Optional<ItemStack> createGroupInsignia(HolderLookup.Provider registries, ResourceLocation groupId, int level) {
        return findGroup(registries, groupId).flatMap(group -> findLevel(group.value().groupInsignias(), level)
                .flatMap(insignia -> buildGroupInsignia(registries, group, insignia)));
    }

    /** Every item the class datapacks define, for the creative tab. Grouped by group, then by class. */
    public static List<ItemStack> createAll(HolderLookup.Provider registries) {
        List<ItemStack> insignias = new ArrayList<>();
        List<Holder.Reference<ClassGroup>> groups = ClassUtil.groups(registries)
                .sorted(Comparator.comparing((Holder.Reference<ClassGroup> group) -> group.key().location()))
                .toList();

        for (Holder.Reference<ClassGroup> group : groups) {
            group.value().groupInsignias().forEach(insignia -> buildGroupInsignia(registries, group, insignia).ifPresent(insignias::add));

            for (PrimaryClassSkill primaryClass : classesIn(registries, group)) {
                group.value().classInsignias().forEach(insignia -> insignias.add(buildClassInsignia(primaryClass, insignia)));
                group.value().subclassInsignia()
                        .flatMap(insignia -> buildSubclassInsignia(registries, primaryClass, insignia))
                        .ifPresent(insignias::add);
            }
        }
        return insignias;
    }

    private static ItemStack buildClassInsignia(PrimaryClassSkill primaryClass, Insignia insignia) {
        return createItem(insignia, List.of(primaryClass.getSkillName()), primaryClass.definition().color(),
                insignia.name().orElse(DEFAULT_LEVELED_NAME), primaryClass.getDisplayName());
    }

    private static Optional<ItemStack> buildSubclassInsignia(HolderLookup.Provider registries, PrimaryClassSkill primaryClass, Insignia insignia) {
        List<String> subClasses = ClassUtil.subClasses(registries)
                .filter(subClass -> subClass.parent().equals(primaryClass.id()))
                .map(IClassSkill::getSkillName)
                .sorted()
                .toList();
        if (subClasses.isEmpty()) return Optional.empty();

        return Optional.of(createItem(insignia, subClasses, primaryClass.definition().color(),
                insignia.name().orElse(DEFAULT_SUBCLASS_NAME), primaryClass.getDisplayName()));
    }

    private static Optional<ItemStack> buildGroupInsignia(HolderLookup.Provider registries, Holder.Reference<ClassGroup> group, Insignia insignia) {
        List<String> classes = classesIn(registries, group).stream().map(IClassSkill::getSkillName).toList();
        if (classes.isEmpty()) return Optional.empty();

        return Optional.of(createItem(insignia, classes, Optional.empty(),
                insignia.name().orElse(DEFAULT_LEVELED_NAME), ClassUtil.groupDisplayName(group.key().location())));
    }

    private static ItemStack createItem(Insignia insignia, List<String> skills, Optional<String> classColor, String nameKey, Component subjectName) {
        TextureType textureType = EnumNames.parse(TextureType.class, insignia.textureType()).orElse(TextureType.INSIGNIA);
        Rank rank = EnumNames.parse(Rank.class, insignia.rank()).orElse(Rank.PLAIN);
        String color = insignia.color().or(() -> classColor).orElse(FALLBACK_COLOR);
        // The name is set as the item name below, so Skill Books' own name key stays empty.
        String noNameKey = "";

        ItemStack item = new ItemStack(ItemRegistry.CLASS_GRANT.get());
        new SkillGrantData(noNameKey, skills, EnumNames.write(ApplicationType.SET), insignia.level(), insignia.experienceCost(),
                textureType, rank, Color.parse(color, textureType)).writeTo(item);
        // The item name is translated on each player's client, with the class or group name and level filled in.
        item.set(DataComponents.ITEM_NAME, Component.translatable(nameKey, subjectName, insignia.level()));
        return item;
    }

    private static Optional<Holder.Reference<ClassGroup>> findGroup(HolderLookup.Provider registries, ResourceLocation groupId) {
        return ClassUtil.groups(registries).filter(group -> group.key().location().equals(groupId)).findFirst();
    }

    private static List<PrimaryClassSkill> classesIn(HolderLookup.Provider registries, Holder.Reference<ClassGroup> group) {
        return ClassUtil.primaryClasses(registries)
                .filter(primaryClass -> primaryClass.definition().group().equals(group.key().location()))
                .sorted(Comparator.comparing(PrimaryClassSkill::id))
                .toList();
    }

    private static Optional<Insignia> findLevel(List<Insignia> insignias, int level) {
        return insignias.stream().filter(insignia -> insignia.level() == level).findFirst();
    }
}
