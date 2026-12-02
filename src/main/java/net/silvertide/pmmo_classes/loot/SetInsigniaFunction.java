package net.silvertide.pmmo_classes.loot;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemConditionalFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.items.InsigniaFactory;
import net.silvertide.pmmo_classes.registry.LootFunctionRegistry;
import org.jetbrains.annotations.NotNull;

import java.util.List;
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
    public static final MapCodec<SetInsigniaFunction> CODEC = RecordCodecBuilder.<SetInsigniaFunction>mapCodec(instance -> commonFields(instance).and(instance.group(
            ResourceLocation.CODEC.optionalFieldOf("class").forGetter(function -> function.classId),
            ResourceLocation.CODEC.optionalFieldOf("subclasses_of").forGetter(function -> function.subclassesOfClassId),
            ResourceLocation.CODEC.optionalFieldOf("group").forGetter(function -> function.groupId),
            ExtraCodecs.POSITIVE_INT.optionalFieldOf("level", 1).forGetter(function -> function.level)
    )).apply(instance, SetInsigniaFunction::new)).validate(SetInsigniaFunction::requireOneTarget);

    private final Optional<ResourceLocation> classId;
    private final Optional<ResourceLocation> subclassesOfClassId;
    private final Optional<ResourceLocation> groupId;
    private final int level;

    private SetInsigniaFunction(List<LootItemCondition> conditions, Optional<ResourceLocation> classId,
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
    public @NotNull LootItemFunctionType<SetInsigniaFunction> getType() {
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

    private static DataResult<SetInsigniaFunction> requireOneTarget(SetInsigniaFunction function) {
        long targetCount = Stream.of(function.classId, function.subclassesOfClassId, function.groupId).filter(Optional::isPresent).count();
        return targetCount == 1
                ? DataResult.success(function)
                : DataResult.error(() -> "pmmo_classes:set_insignia needs exactly one of \"class\", \"subclasses_of\" or \"group\"");
    }
}
