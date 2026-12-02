package net.silvertide.pmmo_classes.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class StartupConfig {
    private StartupConfig() {}

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.ConfigValue<Boolean> DEFAULT_CLASSES_IN_NEW_WORLDS;

    static {
        BUILDER.comment("If the built-in \"PMMO Classes: Default Classes\" datapack is turned on by itself in new worlds.");
        BUILDER.comment("Set this to false in a modpack that defines its own classes. It can still be turned on in the datapack list.");
        BUILDER.comment("Worlds that already have the pack on keep it. Needs a game restart.");
        DEFAULT_CLASSES_IN_NEW_WORLDS = BUILDER.define("defaultClassesInNewWorlds", true);

        SPEC = BUILDER.build();
    }
}
