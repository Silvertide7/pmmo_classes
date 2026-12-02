package net.silvertide.pmmo_classes.client.events;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.util.FastColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.client.keybindings.Keybindings;
import net.silvertide.pmmo_classes.registry.ItemRegistry;
import net.silvertide.pmmo_skill_books.client.SkillGrantModelProperty;
import net.silvertide.pmmo_skill_books.data.SkillGrantData;

@EventBusSubscriber(modid = PMMOClasses.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {
    private ClientModEvents() {}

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
