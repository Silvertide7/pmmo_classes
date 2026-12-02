package net.silvertide.pmmo_classes;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.silvertide.pmmo_classes.config.ServerConfig;
import net.silvertide.pmmo_classes.config.StartupConfig;
import net.silvertide.pmmo_classes.registry.ClassRegistries;
import net.silvertide.pmmo_classes.registry.ItemRegistry;
import net.silvertide.pmmo_classes.registry.LootFunctionRegistry;
import net.silvertide.pmmo_classes.registry.TabRegistry;
import org.slf4j.Logger;

@Mod(PMMOClasses.MOD_ID)
public class PMMOClasses {
    public static final String MOD_ID = "pmmo_classes";
    public static final Logger LOGGER = LogUtils.getLogger();

    // The folder inside the mod jar that holds the built-in datapack of original classes.
    private static final String DEFAULT_CLASSES_PACK_PATH = "packs/default_classes";

    public PMMOClasses(IEventBus modEventBus, ModContainer modContainer) {
        ItemRegistry.register(modEventBus);
        TabRegistry.register(modEventBus);
        ClassRegistries.register(modEventBus);
        LootFunctionRegistry.register(modEventBus);
        modEventBus.addListener(PMMOClasses::addDefaultClassesPack);
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, String.format("%s-server.toml", MOD_ID));
        modContainer.registerConfig(ModConfig.Type.STARTUP, StartupConfig.SPEC, String.format("%s-startup.toml", MOD_ID));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    // The original classes ship as a datapack that can be disabled like any other. A pack source that is not
    // added automatically leaves it off in new worlds, for modpacks that bring their own classes.
    private static void addDefaultClassesPack(AddPackFindersEvent event) {
        boolean alwaysActive = false;
        PackSource packSource = StartupConfig.DEFAULT_CLASSES_IN_NEW_WORLDS.get()
                ? PackSource.BUILT_IN
                : PackSource.create(PackSource.BUILT_IN::decorate, false);
        event.addPackFinders(id(DEFAULT_CLASSES_PACK_PATH), PackType.SERVER_DATA, Component.literal("PMMO Classes: Default Classes"),
                packSource, alwaysActive, Pack.Position.BOTTOM);
    }
}
