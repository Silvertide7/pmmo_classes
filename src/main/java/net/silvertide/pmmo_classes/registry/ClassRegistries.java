package net.silvertide.pmmo_classes.registry;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DataPackRegistryEvent;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.AscendedClassSkill;
import net.silvertide.pmmo_classes.data.ClassGroup;
import net.silvertide.pmmo_classes.data.PrimaryClassSkill;
import net.silvertide.pmmo_classes.data.SubClassSkill;

/**
 * The datapack registries that define classes. A registry named "class" is filled from
 * data/&lt;namespace&gt;/pmmo_classes/class/&lt;name&gt;.json, and so on for the others.
 */
public final class ClassRegistries {
    private ClassRegistries() {}

    public static final ResourceKey<Registry<ClassGroup>> GROUPS = key("group");
    public static final ResourceKey<Registry<PrimaryClassSkill.Definition>> PRIMARY_CLASSES = key("class");
    public static final ResourceKey<Registry<SubClassSkill.Definition>> SUB_CLASSES = key("subclass");
    public static final ResourceKey<Registry<AscendedClassSkill.Definition>> ASCENDED_CLASSES = key("ascended");

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(ClassRegistries::registerDatapackRegistries);
    }

    // Each registry is also synced to clients, which need it for the creative tab and the manage classes screen.
    private static void registerDatapackRegistries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(GROUPS, ClassGroup.CODEC, ClassGroup.CODEC);
        event.dataPackRegistry(PRIMARY_CLASSES, PrimaryClassSkill.Definition.CODEC, PrimaryClassSkill.Definition.CODEC);
        event.dataPackRegistry(SUB_CLASSES, SubClassSkill.Definition.CODEC, SubClassSkill.Definition.CODEC);
        event.dataPackRegistry(ASCENDED_CLASSES, AscendedClassSkill.Definition.CODEC, AscendedClassSkill.Definition.CODEC);
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(PMMOClasses.id(name));
    }
}
