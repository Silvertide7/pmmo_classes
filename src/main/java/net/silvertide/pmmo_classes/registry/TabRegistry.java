package net.silvertide.pmmo_classes.registry;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.ClassGroup;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.Insignia;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_skill_books.data.ApplicationType;
import net.silvertide.pmmo_skill_books.utils.DataComponentUtil;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The creative tab, whose insignias are generated from the class datapacks: each group insignia
 * offers the classes in that group, and each class's subclass insignia offers its subclasses.
 */
public final class TabRegistry {
    private TabRegistry() {}

    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PMMOClasses.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MOD_TAB = CREATIVE_MODE_TABS.register("pmmo_class_tab",
            () -> CreativeModeTab.builder()
                    .icon(TabRegistry::createTabIcon)
                    .title(Component.translatable("creative_tab.pmmo_classes.classes"))
                    .displayItems((displayParameters, output) -> output.acceptAll(createInsignias(displayParameters.holders())))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .build());

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }

    private static Set<ItemStack> createInsignias(HolderLookup.Provider registries) {
        // A set, because a tab rejects the same stack twice and two identical insignia definitions would produce that.
        Set<ItemStack> insignias = ItemStackLinkedSet.createTypeAndComponentsSet();

        // Sorted by id so the tab lists items in the same order every time.
        List<PrimaryClassSkill> primaryClasses = ClassUtil.primaryClasses(registries)
                .sorted(Comparator.comparing(PrimaryClassSkill::id))
                .toList();
        List<Holder.Reference<ClassGroup>> groups = ClassUtil.groups(registries)
                .sorted(Comparator.comparing((Holder.Reference<ClassGroup> group) -> group.key().location()))
                .toList();

        for (Holder.Reference<ClassGroup> group : groups) {
            ResourceLocation groupId = group.key().location();
            List<String> classesInGroup = primaryClasses.stream()
                    .filter(primaryClass -> primaryClass.definition().group().equals(groupId))
                    .map(IClassSkill::getSkillName)
                    .toList();
            group.value().insignias().forEach(insignia -> addInsignia(insignias, insignia, classesInGroup));
        }

        for (PrimaryClassSkill primaryClass : primaryClasses) {
            primaryClass.definition().subclassInsignia().ifPresent(insignia -> {
                List<String> subClassesOfClass = ClassUtil.subClasses(registries)
                        .filter(subClass -> subClass.parent().equals(primaryClass.id()))
                        .map(IClassSkill::getSkillName)
                        .sorted()
                        .toList();
                addInsignia(insignias, insignia, subClassesOfClass);
            });
        }

        return insignias;
    }

    // An insignia with nothing to offer, such as one for an empty group, is left out of the tab.
    private static void addInsignia(Set<ItemStack> insignias, Insignia insignia, List<String> skillsOffered) {
        if (skillsOffered.isEmpty()) return;

        ItemStack classGrant = new ItemStack(ItemRegistry.CLASS_GRANT.get());
        DataComponentUtil.addSkillGrantData(classGrant, insignia.name(), skillsOffered, ApplicationType.SET.name(), (long) insignia.level(),
                insignia.experienceCost(), insignia.textureType(), insignia.rank(), insignia.color());
        insignias.add(classGrant);
    }

    // The tab icon only needs the look of a gold red insignia; it grants nothing.
    private static ItemStack createTabIcon() {
        ItemStack tabIcon = new ItemStack(ItemRegistry.CLASS_GRANT.get());
        DataComponentUtil.addSkillGrantData(tabIcon, "", List.of(), ApplicationType.LEVEL.name(), 1L, 0, "insignia", "gold", "red");
        return tabIcon;
    }
}
