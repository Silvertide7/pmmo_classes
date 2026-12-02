package net.silvertide.pmmo_classes.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.items.InsigniaFactory;
import net.silvertide.pmmo_skill_books.data.ApplicationType;
import net.silvertide.pmmo_skill_books.data.Color;
import net.silvertide.pmmo_skill_books.data.Rank;
import net.silvertide.pmmo_skill_books.data.SkillGrantData;
import net.silvertide.pmmo_skill_books.data.TextureType;

import java.util.List;
import java.util.Set;

/**
 * The creative tab, holding every class grant item the class datapacks define.
 */
public final class TabRegistry {
    private TabRegistry() {}

    private static final String TAB_ICON_SKILL = "pmmo_classes_tab_icon";

    private static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, PMMOClasses.MOD_ID);

    public static final RegistryObject<CreativeModeTab> MOD_TAB = CREATIVE_MODE_TABS.register("pmmo_class_tab",
            () -> CreativeModeTab.builder()
                    .icon(TabRegistry::createTabIcon)
                    .title(Component.translatable("creative_tab.pmmo_classes.classes"))
                    .displayItems((displayParameters, output) -> {
                        // A set, because a tab rejects the same stack twice and two identical insignia definitions would produce that.
                        Set<ItemStack> insignias = ItemStackLinkedSet.createTypeAndTagSet();
                        insignias.addAll(InsigniaFactory.createAll(displayParameters.holders()));
                        output.acceptAll(insignias);
                    })
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .build());

    public static void register(IEventBus modEventBus) {
        CREATIVE_MODE_TABS.register(modEventBus);
    }

    // The tab icon only needs the look of a gold red insignia. Skill Books ignores data with no skills,
    // which would show a plain book, so it names a skill that no class uses.
    private static ItemStack createTabIcon() {
        ItemStack tabIcon = new ItemStack(ItemRegistry.CLASS_GRANT.get());
        new SkillGrantData("", List.of(TAB_ICON_SKILL), ApplicationType.LEVEL, 1, 0, TextureType.INSIGNIA, Rank.GOLD,
                Color.RED.rgb(TextureType.INSIGNIA)).writeTo(tabIcon);
        return tabIcon;
    }
}
