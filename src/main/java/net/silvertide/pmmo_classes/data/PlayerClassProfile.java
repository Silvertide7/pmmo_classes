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
import net.neoforged.neoforge.common.NeoForge;
import net.silvertide.pmmo_classes.api.ClassEvent;
import net.silvertide.pmmo_classes.config.ServerConfig;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_classes.utils.PMMOUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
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

    /** The level the player holds the class at, or 0 if they do not hold it. Ascended classes are always level 1. */
    public long getLevel(IClassSkill classSkill) {
        if (classSkill instanceof PrimaryClassSkill primaryClass && primaryClasses.containsKey(primaryClass)) {
            return levelOf(primaryClasses.get(primaryClass));
        }
        if (classSkill instanceof SubClassSkill subClass && subClasses.containsKey(subClass)) {
            return levelOf(subClasses.get(subClass));
        }
        return classSkill.equals(ascendedClass) ? 1 : 0;
    }

    public static long levelOf(Experience experience) {
        return experience.getLevel().getLevel();
    }

    // ---------------------------------------------------------------------------------------------
    // Rules for gaining a class
    // ---------------------------------------------------------------------------------------------

    /**
     * Whether the player may have the class skill set to the level. Ascended classes are only ever
     * granted by {@link #updateAscendedClass}, so they are always refused here.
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

        return AddClassSkillResult.refused("fall_through");
    }

    private AddClassSkillResult canAddPrimaryClass(PrimaryClassSkill primaryClass, long level) {
        int maxLevel = ServerConfig.MAX_LEVEL_ALLOWED.get();
        if (level > maxLevel) {
            return AddClassSkillResult.refused("above_max_level", maxLevel);
        }

        // A class the player already holds can only go up one level at a time.
        Experience heldExperience = primaryClasses.get(primaryClass);
        if (heldExperience != null) {
            long heldLevel = levelOf(heldExperience);
            if (level == heldLevel + 1) {
                return AddClassSkillResult.allowed();
            }
            if (heldLevel == maxLevel) {
                return AddClassSkillResult.refused("max_level_reached", primaryClass.getDisplayName());
            }
            return AddClassSkillResult.refused("invalid_level", primaryClass.getDisplayName(), heldLevel + 1);
        }

        // From here on this is a class the player does not hold yet.
        if (primaryClasses.size() >= ServerConfig.NUM_CLASSES_ALLOWED.get()) {
            return AddClassSkillResult.refused("class_capacity_reached");
        }

        int secondClassLevelRequirement = ServerConfig.SECOND_CLASS_LEVEL_REQ.get();
        for (Map.Entry<PrimaryClassSkill, Experience> heldClass : primaryClasses.entrySet()) {
            if (levelOf(heldClass.getValue()) < secondClassLevelRequirement) {
                return AddClassSkillResult.refused("below_level_req", secondClassLevelRequirement, heldClass.getKey().getDisplayName());
            }
        }

        if (level != 1) {
            return AddClassSkillResult.refused("level_one_req", primaryClass.getDisplayName());
        }

        return AddClassSkillResult.allowed();
    }

    private AddClassSkillResult canAddSubClass(SubClassSkill subClass, long level) {
        if (level != 1) {
            return AddClassSkillResult.refused("fall_through");
        }
        if (subClasses.containsKey(subClass)) {
            return AddClassSkillResult.refused("duplicate_subclass", subClass.getDisplayName());
        }

        Component parentName = ClassUtil.skillDisplayName(subClass.parent().getPath());
        Optional<Experience> parentExperience = primaryClasses.entrySet().stream()
                .filter(heldClass -> heldClass.getKey().id().equals(subClass.parent()) && levelOf(heldClass.getValue()) >= 1)
                .map(Map.Entry::getValue)
                .findFirst();

        if (parentExperience.isEmpty()) {
            return AddClassSkillResult.refused("no_parent_class", parentName, subClass.getDisplayName());
        }

        int subClassLevelRequirement = ServerConfig.SUB_CLASS_LEVEL_REQ.get();
        if (levelOf(parentExperience.get()) < subClassLevelRequirement) {
            return AddClassSkillResult.refused("sub_level_req_not_met", parentName, subClassLevelRequirement, subClass.getDisplayName());
        }

        // Holding a different subclass of the same parent is allowed here: removeInvalidSubClasses replaces it after the grant.
        return AddClassSkillResult.allowed();
    }

    // ---------------------------------------------------------------------------------------------
    // Rules for keeping classes. These change the player's PMMO skills, and fire ClassEvent.Removed
    // and ClassEvent.Gained so other mods can stop or follow each change.
    // ---------------------------------------------------------------------------------------------

    /**
     * Gives up a primary class at the player's request, with everything that goes with it (see
     * {@link #getClassesLostWith}). Returns the classes removed, or an empty list if the player does
     * not hold the class or another mod cancelled the removal.
     */
    public List<IClassSkill> giveUpPrimaryClass(ServerPlayer serverPlayer, String primaryClassSkill) {
        List<IClassSkill> classesLost = getClassesLostWith(primaryClassSkill);
        boolean removed = removeClasses(serverPlayer, classesLost, ClassEvent.Removed.Reason.PLAYER_REMOVED);
        return removed ? classesLost : List.of();
    }

    /** Removes the lowest level primary classes until the player is within numClassesAllowed. */
    public void removeExcessPrimaryClasses(ServerPlayer serverPlayer) {
        int excessClassCount = primaryClasses.size() - ServerConfig.NUM_CLASSES_ALLOWED.get();
        if (excessClassCount <= 0) return;

        List<IClassSkill> lowestLevelClasses = primaryClasses.entrySet().stream()
                .sorted(Comparator.comparingLong(heldClass -> levelOf(heldClass.getValue())))
                .limit(excessClassCount)
                .<IClassSkill>map(Map.Entry::getKey)
                .toList();

        removeClasses(serverPlayer, lowestLevelClasses, ClassEvent.Removed.Reason.RULES);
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

        List<IClassSkill> orphanedSubClasses = new ArrayList<>();
        List<IClassSkill> replacedSubClasses = new ArrayList<>();
        subClassesByParent.forEach((parentId, siblings) -> {
            if (!heldPrimaryClassIds.contains(parentId)) {
                orphanedSubClasses.addAll(siblings);
            } else if (siblings.size() > 1) {
                SubClassSkill subClassToKeep = siblings.contains(subClassJustAdded) ? subClassJustAdded : siblings.getFirst();
                siblings.stream().filter(sibling -> !sibling.equals(subClassToKeep)).forEach(replacedSubClasses::add);
            }
        });

        removeClasses(serverPlayer, orphanedSubClasses, ClassEvent.Removed.Reason.RULES);
        removeClasses(serverPlayer, replacedSubClasses, ClassEvent.Removed.Reason.REPLACED);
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
            ClassEvent.Removed.Reason reason = earnedAscendedClass.isPresent() ? ClassEvent.Removed.Reason.REPLACED : ClassEvent.Removed.Reason.RULES;
            boolean removed = removeClasses(serverPlayer, List.of(ascendedClass), reason);
            if (!removed) return;
        }
        if (earnedAscendedClass.isEmpty()) return;

        AscendedClassSkill newAscendedClass = earnedAscendedClass.get();
        long ascendedLevel = 1;
        if (NeoForge.EVENT_BUS.post(new ClassEvent.Gained.Pre(serverPlayer, newAscendedClass, ascendedLevel)).isCanceled()) return;

        APIUtils.setLevel(newAscendedClass.getSkillName(), serverPlayer, (int) ascendedLevel);
        refresh(serverPlayer);
        serverPlayer.sendSystemMessage(Component.translatable("pmmo_classes.message.gained_ascended_class", newAscendedClass.getDisplayName()));
        NeoForge.EVENT_BUS.post(new ClassEvent.Gained.Post(serverPlayer, newAscendedClass, ascendedLevel));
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

    /**
     * Removes the classes together, or none of them if another mod cancels any of their
     * ClassEvent.Removed.Pre events. Returns whether they were removed.
     */
    private boolean removeClasses(ServerPlayer serverPlayer, List<IClassSkill> classesToRemove, ClassEvent.Removed.Reason reason) {
        if (classesToRemove.isEmpty()) return true;

        Map<IClassSkill, Long> levelsBeforeRemoval = new LinkedHashMap<>();
        classesToRemove.forEach(classSkill -> levelsBeforeRemoval.put(classSkill, getLevel(classSkill)));

        boolean anyCancelled = false;
        for (Map.Entry<IClassSkill, Long> classToRemove : levelsBeforeRemoval.entrySet()) {
            anyCancelled |= NeoForge.EVENT_BUS.post(new ClassEvent.Removed.Pre(serverPlayer, classToRemove.getKey(), classToRemove.getValue(), reason)).isCanceled();
        }
        if (anyCancelled) return false;

        PMMOUtil.deleteSkills(serverPlayer, classesToRemove.stream().map(IClassSkill::getSkillName).toList());
        refresh(serverPlayer);
        levelsBeforeRemoval.forEach((removedClass, level) ->
                NeoForge.EVENT_BUS.post(new ClassEvent.Removed.Post(serverPlayer, removedClass, level, reason)));
        return true;
    }
}
