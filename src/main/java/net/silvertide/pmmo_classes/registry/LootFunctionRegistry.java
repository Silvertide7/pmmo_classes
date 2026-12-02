package net.silvertide.pmmo_classes.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.loot.SetInsigniaFunction;

public final class LootFunctionRegistry {
    private LootFunctionRegistry() {}

    private static final DeferredRegister<LootItemFunctionType> LOOT_FUNCTIONS = DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, PMMOClasses.MOD_ID);

    public static final RegistryObject<LootItemFunctionType> SET_INSIGNIA =
            LOOT_FUNCTIONS.register("set_insignia", () -> new LootItemFunctionType(new SetInsigniaFunction.Serializer()));

    public static void register(IEventBus modEventBus) {
        LOOT_FUNCTIONS.register(modEventBus);
    }
}
