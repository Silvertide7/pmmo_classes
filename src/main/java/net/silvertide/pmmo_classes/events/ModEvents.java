package net.silvertide.pmmo_classes.events;

import harmonised.pmmo.core.Core;
import harmonised.pmmo.storage.Experience;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.ClassDatapackValidator;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.data.SubClassSkill;
import net.silvertide.pmmo_classes.utils.ClassUtil;
import net.silvertide.pmmo_classes.utils.PMMOUtil;
import net.silvertide.pmmo_skill_books.events.SkillGrantEvent;

import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = PMMOClasses.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class ModEvents {

    @SubscribeEvent
    public static void onServerAboutToStart(ServerAboutToStartEvent event) {
        ClassDatapackValidator.findProblems(event.getServer().registryAccess())
                .forEach(problem -> PMMOClasses.LOGGER.warn("PMMO Classes datapack: {}", problem));
    }

    // Brings a returning player back in line with the rules, which a config or datapack change may have tightened.
    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        removeSkillsWithNoProgress(serverPlayer);

        PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
        classProfile.removeExcessPrimaryClasses(serverPlayer);
        classProfile.removeInvalidSubClasses(serverPlayer, null);
        classProfile.updateAscendedClass(serverPlayer);
    }

    @SubscribeEvent
    public static void onSkillGrantEvent(SkillGrantEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        ClassUtil.getClassSkill(serverPlayer.registryAccess(), event.getSkill()).ifPresent(grantedClass -> {
            PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
            classProfile.updateAscendedClass(serverPlayer);

            // A new subclass replaces the one the player held for the same primary class.
            if (grantedClass instanceof SubClassSkill grantedSubClass) {
                classProfile.removeInvalidSubClasses(serverPlayer, grantedSubClass);
            }
        });
    }

    // A skill sitting at level 0 with no xp would still count as a held class, so clear those out first.
    private static void removeSkillsWithNoProgress(ServerPlayer serverPlayer) {
        Map<String, Experience> playerSkills = Core.get(LogicalSide.SERVER).getData().getXpMap(serverPlayer.getUUID());
        List<String> skillsWithNoProgress = playerSkills.entrySet().stream()
                .filter(skill -> PlayerClassProfile.levelOf(skill.getValue()) == 0L && skill.getValue().getXp() == 0L)
                .map(Map.Entry::getKey)
                .toList();

        PMMOUtil.deleteSkills(serverPlayer, skillsWithNoProgress);
    }
}
