package net.silvertide.pmmo_classes.data;

import harmonised.pmmo.api.APIUtils;
import harmonised.pmmo.core.Core;
import harmonised.pmmo.core.IDataStorage;
import harmonised.pmmo.storage.Experience;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.LogicalSide;
import net.silvertide.pmmo_classes.config.ServerConfig;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_classes.utils.PMMOUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * The classes a player holds, read from their PMMO skills, together with every rule about which
 * classes they may gain and keep.
 *
 * <p>It is a snapshot: build a new one whenever the player's skills may have changed. The methods
 * that remove or grant skills re-read the snapshot themselves.
 */
public class PlayerClassProfile {
    // Sorting by id keeps the manage classes screen and the cleanup rules in a stable order.
    private static final Comparator<IClassSkill> BY_ID = Comparator.comparing(IClassSkill::id);

    private final HolderLookup.Provider registries;
    private final Map<PrimaryClassSkill, Experience> primaryClasses = new TreeMap<>(BY_ID);
    private final Map<SubClassSkill, Experience> subClasses = new TreeMap<>(BY_ID);
    private @Nullable AscendedClassSkill ascendedClass;

    public PlayerClassProfile(Player player) {
        this.registries = player.registryAccess();
        refresh(player);
    }

    private void refresh(Player player) {
        primaryClasses.clear();
        subClasses.clear();
        ascendedClass = null;

        boolean isServerSide = player instanceof ServerPlayer;
        IDataStorage pmmoData = Core.get(isServerSide ? LogicalSide.SERVER : LogicalSide.CLIENT).getData();
        if (pmmoData == null) return;

        // The client only holds its own player's skills, which PMMO looks up with a null id.
        UUID playerId = isServerSide ? player.getUUID() : null;
        pmmoData.getXpMap(playerId).forEach((skill, experience) -> {
            ClassUtil.getPrimaryClass(registries, skill).ifPresent(primaryClass -> primaryClasses.put(primaryClass, experience));
            ClassUtil.getSubClass(registries, skill).ifPresent(subClass -> subClasses.put(subClass, experience));
            if (ascendedClass == null) {
                ascendedClass = ClassUtil.getAscendedClass(registries, skill).orElse(null);
            }
        });
    }

    // ---------------------------------------------------------------------------------------------
    // What the player holds
    // ---------------------------------------------------------------------------------------------

    /** Each primary class the player holds with their experience in it. */
    public Map<PrimaryClassSkill, Experience> getPrimaryClasses() {
        return primaryClasses;
    }

    public Set<SubClassSkill> getSubClasses() {
        return subClasses.keySet();
    }

    public @Nullable AscendedClassSkill getAscendedClass() {
        return ascendedClass;
    }

    /** The subclass the player holds for this primary class, if any. */
    public Optional<SubClassSkill> findSubClassOf(PrimaryClassSkill primaryClass) {
        return subClasses.entrySet().stream()
                .filter(subClass -> levelOf(subClass.getValue()) >= 1 && subClass.getKey().parent().equals(primaryClass.id()))
                .map(Map.Entry::getKey)
                .findFirst();
    }

    /**
     * Everything the player loses by giving up a primary class: the class, its subclasses, and the
     * ascended class if it was earned through that primary. Empty if the player does not hold the class.
     */
    public List<IClassSkill> getClassesLostWith(String primaryClassSkill) {
        List<IClassSkill> classesLost = new ArrayList<>();

        primaryClasses.keySet().stream()
                .filter(primaryClass -> primaryClass.getSkillName().equals(primaryClassSkill))
                .findFirst()
                .ifPresent(primaryClass -> {
                    classesLost.add(primaryClass);
                    subClasses.keySet().stream()
                            .filter(subClass -> subClass.parent().equals(primaryClass.id()))
                            .forEach(classesLost::add);
                    if (ascendedClass != null && ascendedClass.requires(primaryClass)) {
                        classesLost.add(ascendedClass);
                    }
                });

        return classesLost;
    }

    public static long levelOf(Experience experience) {
        return experience.getLevel().getLevel();
    }

    // ---------------------------------------------------------------------------------------------
    // Rules for gaining a class
    // ---------------------------------------------------------------------------------------------

    /**
     * Whether the player may have the class skill set to the level.
     *
     * @param level the level the skill would end up at, not the number of levels gained
     */
    public AddClassSkillResult canAddClassSkill(String skill, long level) {
        Optional<PrimaryClassSkill> primaryClass = ClassUtil.getPrimaryClass(registries, skill);
        if (primaryClass.isPresent()) {
            return canAddPrimaryClass(primaryClass.get(), level);
        }

        Optional<SubClassSkill> subClass = ClassUtil.getSubClass(registries, skill);
        if (subClass.isPresent()) {
            return canAddSubClass(subClass.get(), level);
        }

        Optional<AscendedClassSkill> ascendedClassToAdd = ClassUtil.getAscendedClass(registries, skill);
        if (ascendedClassToAdd.isPresent()) {
            return canAddAscendedClass(ascendedClassToAdd.get(), level);
        }

        return AddClassSkillResult.failure("fall_through");
    }

    private AddClassSkillResult canAddPrimaryClass(PrimaryClassSkill primaryClass, long level) {
        int maxLevel = ServerConfig.MAX_LEVEL_ALLOWED.get();
        if (level > maxLevel) {
            return AddClassSkillResult.failure("above_max_level", maxLevel);
        }

        // A class the player already holds can only go up one level at a time.
        Experience heldExperience = primaryClasses.get(primaryClass);
        if (heldExperience != null) {
            long heldLevel = levelOf(heldExperience);
            if (level == heldLevel + 1) {
                return AddClassSkillResult.success("primary_success", primaryClass.getDisplayName(), level);
            }
            if (heldLevel == maxLevel) {
                return AddClassSkillResult.failure("max_level_reached", primaryClass.getDisplayName());
            }
            return AddClassSkillResult.failure("invalid_level", primaryClass.getDisplayName(), heldLevel + 1);
        }

        // From here on this is a class the player does not hold yet.
        if (primaryClasses.size() >= ServerConfig.NUM_CLASSES_ALLOWED.get()) {
            return AddClassSkillResult.failure("class_capacity_reached");
        }

        int secondClassLevelRequirement = ServerConfig.SECOND_CLASS_LEVEL_REQ.get();
        for (Map.Entry<PrimaryClassSkill, Experience> heldClass : primaryClasses.entrySet()) {
            if (levelOf(heldClass.getValue()) < secondClassLevelRequirement) {
                return AddClassSkillResult.failure("below_level_req", secondClassLevelRequirement, heldClass.getKey().getDisplayName());
            }
        }

        if (level != 1) {
            return AddClassSkillResult.failure("level_one_req", primaryClass.getDisplayName());
        }

        return AddClassSkillResult.success("primary_success", primaryClass.getDisplayName(), level);
    }

    private AddClassSkillResult canAddSubClass(SubClassSkill subClass, long level) {
        if (level != 1) {
            return AddClassSkillResult.failure("fall_through");
        }
        if (subClasses.containsKey(subClass)) {
            return AddClassSkillResult.failure("duplicate_subclass", subClass.getDisplayName());
        }

        Component parentName = ClassUtil.skillDisplayName(subClass.parent().getPath());
        Optional<Experience> parentExperience = primaryClasses.entrySet().stream()
                .filter(heldClass -> heldClass.getKey().id().equals(subClass.parent()) && levelOf(heldClass.getValue()) >= 1)
                .map(Map.Entry::getValue)
                .findFirst();

        if (parentExperience.isEmpty()) {
            return AddClassSkillResult.failure("no_parent_class", parentName, subClass.getDisplayName());
        }

        int subClassLevelRequirement = ServerConfig.SUB_CLASS_LEVEL_REQ.get();
        if (levelOf(parentExperience.get()) < subClassLevelRequirement) {
            return AddClassSkillResult.failure("sub_level_req_not_met", parentName, subClassLevelRequirement, subClass.getDisplayName());
        }

        // Holding a different subclass of the same parent is allowed here: removeInvalidSubClasses replaces it after the grant.
        return AddClassSkillResult.success("sub_success", parentName, subClass.getDisplayName());
    }

    private AddClassSkillResult canAddAscendedClass(AscendedClassSkill ascendedClassToAdd, long level) {
        if (level != 1) {
            return AddClassSkillResult.failure("fall_through");
        }
        if (ascendedClass != null) {
            return AddClassSkillResult.failure("only_one_ascended_class");
        }
        return AddClassSkillResult.success("ascended_success", ascendedClassToAdd.getDisplayName());
    }

    // ---------------------------------------------------------------------------------------------
    // Rules for keeping classes. These change the player's PMMO skills.
    // ---------------------------------------------------------------------------------------------

    /** Removes the lowest level primary classes until the player is within numClassesAllowed. */
    public void removeExcessPrimaryClasses(ServerPlayer serverPlayer) {
        int excessClassCount = primaryClasses.size() - ServerConfig.NUM_CLASSES_ALLOWED.get();
        if (excessClassCount <= 0) return;

        List<String> lowestLevelClasses = primaryClasses.entrySet().stream()
                .sorted(Comparator.comparingLong(heldClass -> levelOf(heldClass.getValue())))
                .limit(excessClassCount)
                .map(heldClass -> heldClass.getKey().getSkillName())
                .toList();

        removeSkills(serverPlayer, lowestLevelClasses);
    }

    /**
     * Removes subclasses whose primary class the player no longer holds, and all but one subclass
     * of each primary class.
     *
     * @param subClassJustAdded the subclass to keep when it conflicts with an older one, or null to keep the first
     */
    public void removeInvalidSubClasses(ServerPlayer serverPlayer, @Nullable SubClassSkill subClassJustAdded) {
        Set<ResourceLocation> heldPrimaryClassIds = primaryClasses.keySet().stream().map(PrimaryClassSkill::id).collect(Collectors.toSet());
        Map<ResourceLocation, List<SubClassSkill>> subClassesByParent = subClasses.keySet().stream()
                .collect(Collectors.groupingBy(SubClassSkill::parent, TreeMap::new, Collectors.toList()));

        Set<String> subClassesToRemove = new LinkedHashSet<>();
        subClassesByParent.forEach((parentId, siblings) -> {
            if (!heldPrimaryClassIds.contains(parentId)) {
                siblings.forEach(orphan -> subClassesToRemove.add(orphan.getSkillName()));
            } else if (siblings.size() > 1) {
                SubClassSkill subClassToKeep = siblings.contains(subClassJustAdded) ? subClassJustAdded : siblings.getFirst();
                siblings.stream()
                        .filter(sibling -> !sibling.equals(subClassToKeep))
                        .forEach(replaced -> subClassesToRemove.add(replaced.getSkillName()));
            }
        });

        removeSkills(serverPlayer, subClassesToRemove);
    }

    /**
     * Grants the ascended class the player has earned and removes any other they hold. One is earned
     * when exactly two primary classes reach ascendedClassLevelReq and a datapack defines an ascended
     * class for that pair.
     */
    public void updateAscendedClass(ServerPlayer serverPlayer) {
        Optional<AscendedClassSkill> earnedAscendedClass = findEarnedAscendedClass();
        boolean nothingToChange = Objects.equals(ascendedClass, earnedAscendedClass.orElse(null));
        if (nothingToChange) return;

        if (ascendedClass != null) {
            PMMOUtil.deleteSkills(serverPlayer, List.of(ascendedClass.getSkillName()));
        }
        earnedAscendedClass.ifPresent(newAscendedClass -> {
            APIUtils.setLevel(newAscendedClass.getSkillName(), serverPlayer, 1);
            serverPlayer.sendSystemMessage(Component.translatable("pmmo_classes.message.gained_ascended_class", newAscendedClass.getDisplayName()));
        });
        refresh(serverPlayer);
    }

    private Optional<AscendedClassSkill> findEarnedAscendedClass() {
        if (!ServerConfig.ASCENDED_CLASSES_ACTIVE.get()) return Optional.empty();

        int ascendedClassLevelRequirement = ServerConfig.ASCENDED_CLASS_LEVEL_REQ.get();
        List<PrimaryClassSkill> qualifyingClasses = primaryClasses.entrySet().stream()
                .filter(heldClass -> levelOf(heldClass.getValue()) >= ascendedClassLevelRequirement)
                .map(Map.Entry::getKey)
                .toList();

        if (qualifyingClasses.size() != 2) return Optional.empty();
        return ClassUtil.getAscendedClass(registries, qualifyingClasses.get(0), qualifyingClasses.get(1));
    }

    private void removeSkills(ServerPlayer serverPlayer, Collection<String> skills) {
        if (skills.isEmpty()) return;
        PMMOUtil.deleteSkills(serverPlayer, List.copyOf(skills));
        refresh(serverPlayer);
    }
}
