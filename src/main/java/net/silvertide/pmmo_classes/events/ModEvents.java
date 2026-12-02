package net.silvertide.pmmo_classes.events;

import harmonised.pmmo.api.APIUtils;
import harmonised.pmmo.core.Core;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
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

@Mod.EventBusSubscriber(modid = PMMOClasses.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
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

        removeClassesWithNoProgress(serverPlayer);

        PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
        classProfile.removeExcessPrimaryClasses(serverPlayer);
        classProfile.removeInvalidSubClasses(serverPlayer, null);
        classProfile.updateAscendedClass(serverPlayer);
    }

    // Every PMMO Skill Books item, not only insignias, has to follow the class rules when it grants a class skill.
    // Cancelling keeps the item and the player's experience levels.
    @SubscribeEvent
    public static void onSkillGrantPre(SkillGrantEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;
        String skill = event.getSkill();
        if (ClassUtil.getClassSkill(serverPlayer.level().registryAccess(), skill).isEmpty()) return;

        // The rules judge the level the class would end up at. Raw xp could land on any level, so it is never allowed.
        PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
        AddClassSkillResult result = switch (event.getApplicationType()) {
            case SET -> classProfile.canAddClassSkill(skill, event.getApplicationValue());
            case LEVEL -> classProfile.canAddClassSkill(skill, APIUtils.getLevel(skill, serverPlayer) + event.getApplicationValue());
            case XP -> AddClassSkillResult.refused("fall_through");
        };

        if (!result.success()) {
            event.setCanceled(true);
            boolean showAboveHotbar = true;
            serverPlayer.displayClientMessage(result.message(), showAboveHotbar);
        }
    }

    @SubscribeEvent
    public static void onSkillGrantPost(SkillGrantEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        ClassUtil.getClassSkill(serverPlayer.level().registryAccess(), event.getSkill()).ifPresent(grantedClass -> {
            PlayerClassProfile classProfile = new PlayerClassProfile(serverPlayer);
            classProfile.updateAscendedClass(serverPlayer);

            // A new subclass replaces the one the player held for the same primary class.
            if (grantedClass instanceof SubClassSkill grantedSubClass) {
                classProfile.removeInvalidSubClasses(serverPlayer, grantedSubClass);
            }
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
