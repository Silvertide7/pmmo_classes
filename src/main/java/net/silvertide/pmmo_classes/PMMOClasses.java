package net.silvertide.pmmo_classes;

import com.mojang.logging.LogUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.silvertide.pmmo_classes.config.CommonConfig;
import net.silvertide.pmmo_classes.config.ServerConfig;
import net.silvertide.pmmo_classes.network.PacketHandler;
import net.silvertide.pmmo_classes.registry.ClassRegistries;
import net.silvertide.pmmo_classes.registry.ItemRegistry;
import net.silvertide.pmmo_classes.registry.LootFunctionRegistry;
import net.silvertide.pmmo_classes.registry.TabRegistry;
import org.slf4j.Logger;

import java.nio.file.Path;

@Mod(PMMOClasses.MOD_ID)
public class PMMOClasses {
    public static final String MOD_ID = "pmmo_classes";
    public static final Logger LOGGER = LogUtils.getLogger();

    // The folder inside the mod jar that holds the built-in datapack of original classes.
    private static final String DEFAULT_CLASSES_PACK_PATH = "packs/default_classes";
    private static final String DEFAULT_CLASSES_PACK_ID = "mod/" + MOD_ID + ":" + DEFAULT_CLASSES_PACK_PATH;

    public PMMOClasses() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();
        ItemRegistry.register(modEventBus);
        TabRegistry.register(modEventBus);
        ClassRegistries.register(modEventBus);
        LootFunctionRegistry.register(modEventBus);
        modEventBus.addListener(PMMOClasses::addDefaultClassesPack);
        modEventBus.addListener(PMMOClasses::onCommonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, String.format("%s-server.toml", MOD_ID));
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC, String.format("%s-common.toml", MOD_ID));
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(PacketHandler::register);
    }

    // The original classes ship as a datapack that is enabled by default and can be disabled like any other.
    private static void addDefaultClassesPack(AddPackFindersEvent event) {
        if (event.getPackType() != PackType.SERVER_DATA) return;

        Path packRoot = ModList.get().getModFileById(MOD_ID).getFile().findResource(DEFAULT_CLASSES_PACK_PATH);
        boolean alwaysActive = false;
        boolean isBuiltIn = true;
        // A pack source that is not added automatically leaves the pack off in new worlds, for modpacks that bring
        // their own classes. The common config is loaded long before any world, so it can be read here.
        PackSource packSource = CommonConfig.DEFAULT_CLASSES_IN_NEW_WORLDS.get()
                ? PackSource.BUILT_IN
                : PackSource.create(PackSource.BUILT_IN::decorate, false);
        Pack pack = Pack.readMetaAndCreate(DEFAULT_CLASSES_PACK_ID, Component.literal("PMMO Classes: Default Classes"), alwaysActive,
                packId -> new PathPackResources(packId, packRoot, isBuiltIn), PackType.SERVER_DATA, Pack.Position.BOTTOM, packSource);
        if (pack == null) {
            LOGGER.error("Could not read the built-in datapack at {}", DEFAULT_CLASSES_PACK_PATH);
            return;
        }
        event.addRepositorySource(addPack -> addPack.accept(pack));
    }
}
