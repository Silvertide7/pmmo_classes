package net.silvertide.pmmo_classes.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class CommonConfig {
    private CommonConfig() {}

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<Boolean> DEFAULT_CLASSES_IN_NEW_WORLDS;

    static {
        BUILDER.comment("If the built-in \"PMMO Classes: Default Classes\" datapack is turned on by itself in new worlds.");
        BUILDER.comment("Set this to false in a modpack that defines its own classes. It can still be turned on in the datapack list.");
        BUILDER.comment("Worlds that already have the pack on keep it. Needs a game restart.");
        DEFAULT_CLASSES_IN_NEW_WORLDS = BUILDER.define("defaultClassesInNewWorlds", true);

        SPEC = BUILDER.build();
    }
}
