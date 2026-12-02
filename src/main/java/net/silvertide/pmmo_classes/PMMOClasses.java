package net.silvertide.pmmo_classes;

import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.util.FastColor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.event.AddPackFindersEvent;
import net.silvertide.pmmo_classes.client.keybindings.Keybindings;
import net.silvertide.pmmo_classes.config.ServerConfig;
import net.silvertide.pmmo_classes.registry.ClassRegistries;
import net.silvertide.pmmo_classes.registry.ItemRegistry;
import net.silvertide.pmmo_classes.registry.LootFunctionRegistry;
import net.silvertide.pmmo_classes.registry.TabRegistry;
import net.silvertide.pmmo_skill_books.client.SkillGrantModelProperty;
import net.silvertide.pmmo_skill_books.data.SkillGrantData;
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
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    // The original classes ship as a datapack that is enabled by default and can be disabled like any other.
    private static void addDefaultClassesPack(AddPackFindersEvent event) {
        boolean alwaysActive = false;
        event.addPackFinders(id(DEFAULT_CLASSES_PACK_PATH), PackType.SERVER_DATA, Component.literal("PMMO Classes: Default Classes"),
                PackSource.BUILT_IN, alwaysActive, Pack.Position.BOTTOM);
    }

    @EventBusSubscriber(modid = MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientEvents {
        // PMMO Skill Books only sets these up for its own item, so the class grant item needs the same.
        // Layer 0 of the models is the tinted overlay, as in Skill Books' models/item/skill_grant.json.
        private static final int OVERLAY_TINT_INDEX = 0;
        private static final int NO_TINT = -1;

        // Lets the class grant item model pick its texture type and rank from the data on the stack.
        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> ItemProperties.register(ItemRegistry.CLASS_GRANT.get(), SkillGrantModelProperty.ID,
                    (stack, level, entity, seed) -> SkillGrantModelProperty.getValue(stack)));
        }

        // Tints the overlay with the color stored on the stack.
        @SubscribeEvent
        public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
            event.register((stack, tintIndex) -> tintIndex == OVERLAY_TINT_INDEX
                            ? SkillGrantData.of(stack).map(data -> FastColor.ARGB32.opaque(data.color())).orElse(NO_TINT)
                            : NO_TINT,
                    ItemRegistry.CLASS_GRANT.get());
        }

        @SubscribeEvent
        public static void registerKeys(RegisterKeyMappingsEvent event) {
            event.register(Keybindings.INSTANCE.openManageClassesKey);
        }
    }
}
