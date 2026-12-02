package net.silvertide.pmmo_classes.loot;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.items.InsigniaFactory;
import net.silvertide.pmmo_classes.registry.LootFunctionRegistry;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.stream.Stream;

/**
 * Loot function that turns the dropped item into a class grant item built from the class datapacks.
 * Exactly one of the three targets must be given:
 *
 * <pre>
 * { "function": "pmmo_classes:set_insignia", "class": "pmmo_classes:wizard", "level": 2 }
 * { "function": "pmmo_classes:set_insignia", "subclasses_of": "pmmo_classes:wizard" }
 * { "function": "pmmo_classes:set_insignia", "group": "pmmo_classes:mage", "level": 1 }
 * </pre>
 *
 * If the datapacks define no such item, nothing drops and a warning is logged.
 */
public class SetInsigniaFunction extends LootItemConditionalFunction {
    private static final String CLASS_KEY = "class";
    private static final String SUBCLASSES_OF_KEY = "subclasses_of";
    private static final String GROUP_KEY = "group";
    private static final String LEVEL_KEY = "level";
    private static final int DEFAULT_LEVEL = 1;

    private final Optional<ResourceLocation> classId;
    private final Optional<ResourceLocation> subclassesOfClassId;
    private final Optional<ResourceLocation> groupId;
    private final int level;

    private SetInsigniaFunction(LootItemCondition[] conditions, Optional<ResourceLocation> classId,
                                Optional<ResourceLocation> subclassesOfClassId, Optional<ResourceLocation> groupId, int level) {
        super(conditions);
        this.classId = classId;
        this.subclassesOfClassId = subclassesOfClassId;
        this.groupId = groupId;
        this.level = level;
    }

    @Override
    protected @NotNull ItemStack run(@NotNull ItemStack stack, @NotNull LootContext context) {
        Optional<ItemStack> insignia = createInsignia(context.getLevel().registryAccess());
        if (insignia.isEmpty()) {
            PMMOClasses.LOGGER.warn("Loot function pmmo_classes:set_insignia found no item for {}; nothing dropped.", describeTarget());
            return ItemStack.EMPTY;
        }
        return insignia.get();
    }

    @Override
    public @NotNull LootItemFunctionType getType() {
        return LootFunctionRegistry.SET_INSIGNIA.get();
    }

    private Optional<ItemStack> createInsignia(HolderLookup.Provider registries) {
        if (classId.isPresent()) {
            return InsigniaFactory.createClassInsignia(registries, classId.get(), level);
        }
        if (subclassesOfClassId.isPresent()) {
            return InsigniaFactory.createSubclassInsignia(registries, subclassesOfClassId.get());
        }
        return groupId.flatMap(id -> InsigniaFactory.createGroupInsignia(registries, id, level));
    }

    private String describeTarget() {
        if (classId.isPresent()) {
            return "class " + classId.get() + " level " + level;
        }
        if (subclassesOfClassId.isPresent()) {
            return "subclasses of " + subclassesOfClassId.get();
        }
        return "group " + groupId.map(ResourceLocation::toString).orElse("") + " level " + level;
    }

    public static class Serializer extends LootItemConditionalFunction.Serializer<SetInsigniaFunction> {
        @Override
        public void serialize(@NotNull JsonObject json, @NotNull SetInsigniaFunction function, @NotNull JsonSerializationContext context) {
            super.serialize(json, function, context);
            function.classId.ifPresent(id -> json.addProperty(CLASS_KEY, id.toString()));
            function.subclassesOfClassId.ifPresent(id -> json.addProperty(SUBCLASSES_OF_KEY, id.toString()));
            function.groupId.ifPresent(id -> json.addProperty(GROUP_KEY, id.toString()));
            json.addProperty(LEVEL_KEY, function.level);
        }

        @Override
        public @NotNull SetInsigniaFunction deserialize(@NotNull JsonObject json, @NotNull JsonDeserializationContext context, LootItemCondition @NotNull [] conditions) {
            Optional<ResourceLocation> classId = readId(json, CLASS_KEY);
            Optional<ResourceLocation> subclassesOfClassId = readId(json, SUBCLASSES_OF_KEY);
            Optional<ResourceLocation> groupId = readId(json, GROUP_KEY);

            long targetCount = Stream.of(classId, subclassesOfClassId, groupId).filter(Optional::isPresent).count();
            if (targetCount != 1) {
                throw new JsonSyntaxException("pmmo_classes:set_insignia needs exactly one of \"class\", \"subclasses_of\" or \"group\"");
            }

            int level = GsonHelper.getAsInt(json, LEVEL_KEY, DEFAULT_LEVEL);
            if (level < 1) {
                throw new JsonSyntaxException("pmmo_classes:set_insignia needs a level of 1 or more but has " + level);
            }
            return new SetInsigniaFunction(conditions, classId, subclassesOfClassId, groupId, level);
        }

        private static Optional<ResourceLocation> readId(JsonObject json, String key) {
            return json.has(key) ? Optional.of(new ResourceLocation(GsonHelper.getAsString(json, key))) : Optional.empty();
        }
    }
}
