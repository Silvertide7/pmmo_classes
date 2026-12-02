package net.silvertide.pmmo_classes.events;

import harmonised.pmmo.core.Core;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.silvertide.pmmo_classes.api.ClassEvent;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.AddClassSkillResult;
import net.silvertide.pmmo_classes.data.ClassDatapackValidator;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.data.SubClassSkill;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_classes.utils.PMMOUtil;
import net.silvertide.pmmo_skill_books.events.custom.SkillGrantEvent;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Mod.EventBusSubscriber(modid = PMMOClasses.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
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
        Optional<IClassSkill> grantedClass = ClassUtil.getClassSkill(serverPlayer.level().registryAccess(), skill);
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

        ClassEvent classEvent = heldLevel > 0
                ? new ClassEvent.Leveled.Pre(serverPlayer, grantedClass.get(), heldLevel, resultingLevel)
                : new ClassEvent.Gained.Pre(serverPlayer, grantedClass.get(), resultingLevel);
        if (MinecraftForge.EVENT_BUS.post(classEvent)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onSkillGrantPost(SkillGrantEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        ClassUtil.getClassSkill(serverPlayer.level().registryAccess(), event.getSkill()).ifPresent(grantedClass -> {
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
            MinecraftForge.EVENT_BUS.post(classEvent);

            classProfile.updateAscendedClass(serverPlayer);
        });
    }

    // A skill sitting at level 0 with no xp would still count as a held class, so clear those out first.
    private static void removeClassesWithNoProgress(ServerPlayer serverPlayer) {
        Map<String, Long> playerSkills = Core.get(LogicalSide.SERVER).getData().getXpMap(serverPlayer.getUUID());
        List<String> classesWithNoProgress = playerSkills.entrySet().stream()
                .filter(skill -> skill.getValue() == 0L)
                .filter(skill -> ClassUtil.getClassSkill(serverPlayer.level().registryAccess(), skill.getKey()).isPresent())
                .map(Map.Entry::getKey)
                .toList();

        PMMOUtil.deleteSkills(serverPlayer, classesWithNoProgress);
    }
}
