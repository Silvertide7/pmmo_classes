package net.silvertide.pmmo_classes.events;

import harmonised.pmmo.core.Core;
import harmonised.pmmo.storage.Experience;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.api.ClassEvent;
import net.silvertide.pmmo_classes.data.AddClassSkillResult;
import net.silvertide.pmmo_classes.data.ClassDatapackValidator;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.data.SubClassSkill;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_classes.utils.PMMOUtil;
import net.silvertide.pmmo_skill_books.events.SkillGrantEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@EventBusSubscriber(modid = PMMOClasses.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class ModEvents {
    private static final long NOT_A_LEVEL = -1;

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        ClassDatapackValidator.findProblems(event.getServer().registryAccess())
                .forEach(problem -> PMMOClasses.LOGGER.warn("PMMO Classes datapack: {}", problem));
    }

    // Brings a returning player back in line with the rules, which a config or datapack change may have tightened.
    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        removeClassesWithNoProgress(serverPlayer);

        PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
        classProfile.removeExcessPrimaryClasses(serverPlayer);
        classProfile.removeInvalidSubClasses(serverPlayer, null);
        classProfile.updateAscendedClass(serverPlayer);
    }

    // Every PMMO Skill Books item, not only insignias, has to follow the class rules when it grants a class skill.
    // Cancelling keeps the item and the player's experience levels. This runs last, so ClassEvent.Gained.Pre and
    // ClassEvent.Leveled.Pre only fire for grants no other mod has already stopped.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onSkillGrantPre(SkillGrantEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;
        String skill = event.getSkill();
        Optional<IClassSkill> grantedClass = ClassUtil.getClassSkill(serverPlayer.registryAccess(), skill);
        if (grantedClass.isEmpty()) return;

        // The rules judge the level the class would end up at. Raw xp could land on any level, so it is never allowed.
        PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
        long heldLevel = classProfile.getLevel(grantedClass.get());
        long resultingLevel = switch (event.getApplicationType()) {
            case SET -> event.getApplicationValue();
            case LEVEL -> heldLevel + event.getApplicationValue();
            case XP -> NOT_A_LEVEL;
        };
        AddClassSkillResult result = resultingLevel == NOT_A_LEVEL
                ? AddClassSkillResult.refused("fall_through")
                : classProfile.canAddClassSkill(skill, resultingLevel);

        if (!result.success()) {
            event.setCanceled(true);
            boolean showAboveHotbar = true;
            serverPlayer.displayClientMessage(result.message(), showAboveHotbar);
            return;
        }

        boolean cancelledByAnotherMod = heldLevel > 0
                ? NeoForge.EVENT_BUS.post(new ClassEvent.Leveled.Pre(serverPlayer, grantedClass.get(), heldLevel, resultingLevel)).isCanceled()
                : NeoForge.EVENT_BUS.post(new ClassEvent.Gained.Pre(serverPlayer, grantedClass.get(), resultingLevel)).isCanceled();
        if (cancelledByAnotherMod) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onSkillGrantPost(SkillGrantEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        ClassUtil.getClassSkill(serverPlayer.registryAccess(), event.getSkill()).ifPresent(grantedClass -> {
            PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
            long newLevel = classProfile.getLevel(grantedClass);
            // The rules only let a grant raise a class by exactly one level, from nothing for a new class.
            long oldLevel = newLevel - 1;

            // A new subclass replaces the one the player held for the same primary class. That happens first, so
            // listeners to the event below never see two subclasses of one class.
            if (grantedClass instanceof SubClassSkill grantedSubClass) {
                classProfile.removeInvalidSubClasses(serverPlayer, grantedSubClass);
            }

            ClassEvent classEvent = oldLevel > 0
                    ? new ClassEvent.Leveled.Post(serverPlayer, grantedClass, oldLevel, newLevel)
                    : new ClassEvent.Gained.Post(serverPlayer, grantedClass, newLevel);
            NeoForge.EVENT_BUS.post(classEvent);

            classProfile.updateAscendedClass(serverPlayer);
        });
    }

    // A skill sitting at level 0 with no xp would still count as a held class, so clear those out first.
    private static void removeClassesWithNoProgress(ServerPlayer serverPlayer) {
        Map<String, Experience> playerSkills = Core.get(LogicalSide.SERVER).getData().getXpMap(serverPlayer.getUUID());
        List<String> classesWithNoProgress = playerSkills.entrySet().stream()
                .filter(skill -> PlayerClassProfile.levelOf(skill.getValue()) == 0L && skill.getValue().getXp() == 0L)
                .filter(skill -> ClassUtil.getClassSkill(serverPlayer.registryAccess(), skill.getKey()).isPresent())
                .map(Map.Entry::getKey)
                .toList();

        PMMOUtil.deleteSkills(serverPlayer, classesWithNoProgress);
    }
}
