package net.silvertide.pmmo_classes.gametest;

import com.mojang.authlib.GameProfile;
import harmonised.pmmo.api.APIUtils;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.silvertide.pmmo_classes.PMMOClasses;
import net.silvertide.pmmo_classes.data.ClassDatapackValidator;
import net.silvertide.pmmo_classes.data.IClassSkill;
import net.silvertide.pmmo_classes.data.PlayerClassProfile;
import net.silvertide.pmmo_classes.data.SubClassSkill;
import net.silvertide.pmmo_classes.utils.ClassUtil;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Checks the class rules against the default classes datapack and the default config
 * (two classes, max level 4, second class at 3, subclass at 2, ascended at 4).
 * Run with: ./gradlew runGameTestServer
 */
@GameTestHolder(PMMOClasses.MOD_ID)
@PrefixGameTestTemplate(false)
public class ClassRulesGameTest {
    private static final String EMPTY_STRUCTURE = "empty";

    @GameTest(template = EMPTY_STRUCTURE)
    public static void defaultDatapackHasNoProblems(GameTestHelper helper) {
        List<String> problems = ClassDatapackValidator.findProblems(helper.getLevel().registryAccess());
        helper.assertTrue(problems.isEmpty(), "The default datapack has problems: " + problems);
        helper.assertTrue(ClassUtil.primaryClasses(helper.getLevel().registryAccess()).count() == 13, "Expected the 13 default classes");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void primaryClassesGoUpOneLevelAtATime(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        assertCanAdd(helper, player, "wizard", 1, true);
        assertCanAdd(helper, player, "wizard", 2, false);

        APIUtils.setLevel("wizard", player, 1);
        assertCanAdd(helper, player, "wizard", 2, true);
        assertCanAdd(helper, player, "wizard", 1, false);
        assertCanAdd(helper, player, "wizard", 3, false);

        APIUtils.setLevel("wizard", player, 4);
        assertCanAdd(helper, player, "wizard", 5, false);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void secondClassNeedsTheFirstAtLevelThreeAndThereIsNoThird(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        APIUtils.setLevel("wizard", player, 2);
        assertCanAdd(helper, player, "fighter", 1, false);

        APIUtils.setLevel("wizard", player, 3);
        assertCanAdd(helper, player, "fighter", 1, true);

        APIUtils.setLevel("fighter", player, 1);
        assertCanAdd(helper, player, "rogue", 1, false);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void subClassNeedsItsParentAndReplacesTheOldOne(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        assertCanAdd(helper, player, "evocation", 1, false);
        APIUtils.setLevel("wizard", player, 1);
        assertCanAdd(helper, player, "evocation", 1, false);
        APIUtils.setLevel("wizard", player, 2);
        assertCanAdd(helper, player, "evocation", 1, true);
        assertCanAdd(helper, player, "champion", 1, false);

        APIUtils.setLevel("evocation", player, 1);
        assertCanAdd(helper, player, "evocation", 1, false);
        assertCanAdd(helper, player, "necromancy", 1, true);

        APIUtils.setLevel("necromancy", player, 1);
        SubClassSkill necromancy = ClassUtil.getSubClass(player.registryAccess(), "necromancy").orElseThrow();
        new PlayerClassProfile(player).removeInvalidSubClasses(player, necromancy);
        assertHolds(helper, player, "wizard", "necromancy");

        // Without the parent class the subclass is an orphan.
        APIUtils.setLevel("champion", player, 1);
        new PlayerClassProfile(player).removeInvalidSubClasses(player, null);
        assertHolds(helper, player, "wizard", "necromancy");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void ascendedClassFollowsTheTwoPrimaryClasses(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        APIUtils.setLevel("wizard", player, 4);
        APIUtils.setLevel("sorcerer", player, 3);
        new PlayerClassProfile(player).updateAscendedClass(player);
        assertHolds(helper, player, "sorcerer", "wizard");

        APIUtils.setLevel("sorcerer", player, 4);
        APIUtils.setLevel("evocation", player, 1);
        new PlayerClassProfile(player).updateAscendedClass(player);
        assertHolds(helper, player, "archmage", "evocation", "sorcerer", "wizard");

        List<String> lostWithWizard = new PlayerClassProfile(player).getClassesLostWith("wizard").stream().map(IClassSkill::getSkillName).sorted().toList();
        helper.assertTrue(lostWithWizard.equals(List.of("archmage", "evocation", "wizard")), "Giving up wizard should lose its subclass and the ascended class but was " + lostWithWizard);
        helper.assertTrue(new PlayerClassProfile(player).getClassesLostWith("fighter").isEmpty(), "A class the player does not hold removes nothing");

        APIUtils.setLevel("sorcerer", player, 3);
        new PlayerClassProfile(player).updateAscendedClass(player);
        assertHolds(helper, player, "evocation", "sorcerer", "wizard");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void excessPrimaryClassesAreRemovedLowestFirst(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        APIUtils.setLevel("wizard", player, 3);
        APIUtils.setLevel("fighter", player, 1);
        APIUtils.setLevel("rogue", player, 2);
        new PlayerClassProfile(player).removeExcessPrimaryClasses(player);
        assertHolds(helper, player, "rogue", "wizard");
        helper.succeed();
    }

    // A fresh player per test, so tests cannot see each other's skills.
    private static ServerPlayer newPlayer(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "class_rules_test"));
    }

    private static void assertCanAdd(GameTestHelper helper, ServerPlayer player, String skill, long level, boolean expected) {
        boolean actual = new PlayerClassProfile(player).canAddClassSkill(skill, level).success();
        helper.assertTrue(actual == expected, "Adding " + skill + " at level " + level + " should " + (expected ? "be allowed" : "be refused"));
    }

    // Compares every class the player holds, of all three types, ignoring order.
    private static void assertHolds(GameTestHelper helper, ServerPlayer player, String... expectedSkills) {
        PlayerClassProfile classProfile = new PlayerClassProfile(player);
        Set<String> heldSkills = new TreeSet<>();
        classProfile.getPrimaryClasses().keySet().forEach(primaryClass -> heldSkills.add(primaryClass.getSkillName()));
        classProfile.getSubClasses().forEach(subClass -> heldSkills.add(subClass.getSkillName()));
        if (classProfile.getAscendedClass() != null) heldSkills.add(classProfile.getAscendedClass().getSkillName());

        Set<String> expected = new TreeSet<>(List.of(expectedSkills));
        helper.assertTrue(heldSkills.equals(expected), "Expected the player to hold " + expected + " but they hold " + heldSkills);
    }
}
