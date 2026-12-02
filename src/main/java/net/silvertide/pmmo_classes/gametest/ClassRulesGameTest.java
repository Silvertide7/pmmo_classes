package net.silvertide.pmmo_classes.gametest;

import com.mojang.authlib.GameProfile;
import harmonised.pmmo.api.APIUtils;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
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

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctions;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.silvertide.pmmo_classes.api.ClassEvent;
import net.silvertide.pmmo_classes.items.InsigniaFactory;
import net.silvertide.pmmo_classes.registry.ItemRegistry;
import net.silvertide.pmmo_skill_books.data.ApplicationType;
import net.silvertide.pmmo_skill_books.data.Color;
import net.silvertide.pmmo_skill_books.data.Rank;
import net.silvertide.pmmo_skill_books.data.SkillGrantData;
import net.silvertide.pmmo_skill_books.data.TextureType;
import net.silvertide.pmmo_skill_books.events.SkillGrantEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Checks the class rules and generated items against the default classes datapack and the default config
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

    @GameTest(template = EMPTY_STRUCTURE)
    public static void grantItemsMustFollowTheClassRules(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        helper.assertFalse(isGrantRefused(player, "wizard", ApplicationType.SET, 1), "A first class at level 1 is allowed");
        helper.assertTrue(isGrantRefused(player, "wizard", ApplicationType.SET, 2), "A first class cannot start at level 2");
        helper.assertTrue(isGrantRefused(player, "wizard", ApplicationType.XP, 100), "Raw xp never goes to a class");
        helper.assertFalse(isGrantRefused(player, "mining", ApplicationType.XP, 100), "Skills that are not classes are left alone");
        helper.assertTrue(isGrantRefused(player, "archmage", ApplicationType.SET, 1), "Ascended classes are never granted by an item");

        APIUtils.setLevel("wizard", player, 1);
        helper.assertFalse(isGrantRefused(player, "wizard", ApplicationType.LEVEL, 1), "Adding one level is allowed");
        helper.assertTrue(isGrantRefused(player, "wizard", ApplicationType.LEVEL, 2), "Adding two levels at once is refused");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void classInsigniasAreBuiltFromTheGroupLadder(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();

        SkillGrantData goldWizard = grantDataOf(helper, InsigniaFactory.createClassInsignia(registries, PMMOClasses.id("wizard"), 2));
        helper.assertTrue(goldWizard.skills().equals(List.of("wizard")), "The level 2 wizard insignia should offer only wizard");
        helper.assertTrue(goldWizard.applicationType().equals("set") && goldWizard.applicationValue() == 2, "It should set wizard to level 2");
        helper.assertTrue(goldWizard.rank() == Rank.GOLD && goldWizard.xpLevelCost() == 25, "It should be the gold, 25 level step of the ladder");
        helper.assertTrue(goldWizard.color() == Color.LIGHT_BLUE.rgb(TextureType.INSIGNIA), "It should take the wizard's color");

        ItemStack goldWizardItem = InsigniaFactory.createClassInsignia(registries, PMMOClasses.id("wizard"), 2).orElseThrow();
        helper.assertTrue(goldWizardItem.getHoverName().getContents() instanceof TranslatableContents name && name.getKey().equals("pmmo_classes.insignia.gold"),
                "It should be named by the ladder's name key");

        helper.assertTrue(InsigniaFactory.createClassInsignia(registries, PMMOClasses.id("wizard"), 5).isEmpty(), "The ladder has no level 5");
        helper.assertTrue(InsigniaFactory.createClassInsignia(registries, PMMOClasses.id("not_a_class"), 1).isEmpty(), "Unknown classes have no insignia");

        int classCount = 13;
        int groupCount = 4;
        int ladderSteps = 4;
        int subclassInsigniaPerClass = 1;
        int expectedItemCount = classCount * (ladderSteps + subclassInsigniaPerClass) + groupCount * ladderSteps;
        helper.assertTrue(InsigniaFactory.createAll(registries).size() == expectedItemCount,
                "Every class should get one insignia per ladder step and one subclass insignia, and every group one combo insignia per step");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void groupInsigniaOffersEveryClassInTheGroup(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        SkillGrantData ironMage = grantDataOf(helper, InsigniaFactory.createGroupInsignia(registries, PMMOClasses.id("mage"), 1));
        helper.assertTrue(ironMage.skills().equals(List.of("sorcerer", "warlock", "wizard")), "Expected the three mage classes but got " + ironMage.skills());
        helper.assertTrue(ironMage.applicationValue() == 1 && ironMage.rank() == Rank.IRON, "The iron mage insignia sets the chosen class to level 1");
        helper.assertTrue(ironMage.color() == Color.PURPLE.rgb(TextureType.INSIGNIA), "It keeps the mage insignias' purple");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void subclassInsigniaOffersOnlyThatClassesSubclasses(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        SkillGrantData wizardSubclasses = grantDataOf(helper, InsigniaFactory.createSubclassInsignia(registries, PMMOClasses.id("wizard")));
        helper.assertTrue(wizardSubclasses.skills().equals(List.of("evocation", "graviturgy", "necromancy")),
                "Expected the three wizard subclasses but got " + wizardSubclasses.skills());
        helper.assertTrue(wizardSubclasses.applicationValue() == 1 && wizardSubclasses.rank() == Rank.PLAIN, "Subclasses are set to level 1 by a plain insignia");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void setInsigniaLootFunctionBuildsTheItem(GameTestHelper helper) {
        LootItemFunction goldWizard = parseLootFunction(helper, "{\"function\": \"pmmo_classes:set_insignia\", \"class\": \"pmmo_classes:wizard\", \"level\": 2}");
        LootContext lootContext = new LootContext.Builder(new LootParams.Builder(helper.getLevel()).create(LootContextParamSets.EMPTY)).create(Optional.empty());

        ItemStack dropped = goldWizard.apply(new ItemStack(ItemRegistry.CLASS_GRANT.get()), lootContext);
        SkillGrantData droppedData = grantDataOf(helper, Optional.of(dropped));
        helper.assertTrue(droppedData.skills().equals(List.of("wizard")) && droppedData.applicationValue() == 2, "The loot function should give the level 2 wizard insignia");

        LootItemFunction missingLevel = parseLootFunction(helper, "{\"function\": \"pmmo_classes:set_insignia\", \"class\": \"pmmo_classes:wizard\", \"level\": 9}");
        helper.assertTrue(missingLevel.apply(new ItemStack(ItemRegistry.CLASS_GRANT.get()), lootContext).isEmpty(), "A level the ladder lacks drops nothing");

        boolean twoTargetsRejected = LootItemFunctions.ROOT_CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString("{\"function\": \"pmmo_classes:set_insignia\", \"class\": \"pmmo_classes:wizard\", \"group\": \"pmmo_classes:mage\"}"))
                .isError();
        helper.assertTrue(twoTargetsRejected, "Naming two targets should be a datapack error");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void cancellingClassEventsStopsGrants(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);

        whileListening(ClassEvent.Gained.Pre.class, event -> event.setCanceled(event.getEntity() == player), () ->
                helper.assertTrue(isGrantRefused(player, "wizard", ApplicationType.SET, 1), "A cancelled gain should refuse the grant"));
        helper.assertFalse(isGrantRefused(player, "wizard", ApplicationType.SET, 1), "Without the listener the gain is allowed");

        APIUtils.setLevel("wizard", player, 1);
        whileListening(ClassEvent.Leveled.Pre.class, event -> event.setCanceled(event.getEntity() == player), () ->
                helper.assertTrue(isGrantRefused(player, "wizard", ApplicationType.SET, 2), "A cancelled level up should refuse the grant"));
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void classEventsReportGainsAndLevelUps(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        List<String> postedEvents = new ArrayList<>();

        whileListening(ClassEvent.Gained.Post.class, event -> postedEvents.add("gained " + event.getClassSkill().getSkillName() + " " + event.getLevel()), () ->
                whileListening(ClassEvent.Leveled.Post.class, event -> postedEvents.add("leveled " + event.getClassSkill().getSkillName() + " " + event.getOldLevel() + "->" + event.getNewLevel()), () -> {
                    APIUtils.setLevel("wizard", player, 1);
                    NeoForge.EVENT_BUS.post(new SkillGrantEvent.Post(player, "wizard", ApplicationType.SET, 1));
                    APIUtils.setLevel("wizard", player, 2);
                    NeoForge.EVENT_BUS.post(new SkillGrantEvent.Post(player, "wizard", ApplicationType.SET, 2));
                }));

        helper.assertTrue(postedEvents.equals(List.of("gained wizard 1", "leveled wizard 1->2")), "Unexpected class events: " + postedEvents);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void newSubClassIsReportedAfterTheOldOneIsReplaced(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        APIUtils.setLevel("wizard", player, 2);
        APIUtils.setLevel("evocation", player, 1);
        APIUtils.setLevel("necromancy", player, 1);
        List<String> subClassesSeenByListener = new ArrayList<>();

        whileListening(ClassEvent.Gained.Post.class, event -> new PlayerClassProfile(player).getSubClasses()
                .forEach(subClass -> subClassesSeenByListener.add(subClass.getSkillName())), () ->
                NeoForge.EVENT_BUS.post(new SkillGrantEvent.Post(player, "necromancy", ApplicationType.SET, 1)));

        helper.assertTrue(subClassesSeenByListener.equals(List.of("necromancy")), "The gained event should see only the new subclass but saw " + subClassesSeenByListener);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void classRemovalCanBeCancelledAndIsReported(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        APIUtils.setLevel("wizard", player, 3);
        APIUtils.setLevel("evocation", player, 1);

        whileListening(ClassEvent.Removed.Pre.class, event -> event.setCanceled(event.getClassSkill().getSkillName().equals("evocation")), () ->
                helper.assertTrue(new PlayerClassProfile(player).giveUpPrimaryClass(player, "wizard").isEmpty(), "Cancelling one class keeps everything"));
        assertHolds(helper, player, "evocation", "wizard");

        List<String> removedClasses = new ArrayList<>();
        whileListening(ClassEvent.Removed.Post.class, event -> removedClasses.add(event.getClassSkill().getSkillName() + " " + event.getLevel() + " " + event.getReason()), () ->
                new PlayerClassProfile(player).giveUpPrimaryClass(player, "wizard"));
        assertHolds(helper, player);
        helper.assertTrue(removedClasses.equals(List.of("wizard 3 PLAYER_REMOVED", "evocation 1 PLAYER_REMOVED")), "Unexpected removals: " + removedClasses);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public static void ascendedClassCanBeStoppedAndIsReported(GameTestHelper helper) {
        ServerPlayer player = newPlayer(helper);
        APIUtils.setLevel("wizard", player, 4);
        APIUtils.setLevel("sorcerer", player, 4);

        whileListening(ClassEvent.Gained.Pre.class, event -> event.setCanceled(true), () ->
                new PlayerClassProfile(player).updateAscendedClass(player));
        assertHolds(helper, player, "sorcerer", "wizard");

        List<String> gainedClasses = new ArrayList<>();
        whileListening(ClassEvent.Gained.Post.class, event -> gainedClasses.add(event.getClassSkill().getSkillName()), () ->
                new PlayerClassProfile(player).updateAscendedClass(player));
        assertHolds(helper, player, "archmage", "sorcerer", "wizard");
        helper.assertTrue(gainedClasses.equals(List.of("archmage")), "Expected one gained event for archmage but got " + gainedClasses);
        helper.succeed();
    }

    // The listener only exists while the action runs, so it cannot affect other tests.
    private static <T extends Event> void whileListening(Class<T> eventType, Consumer<T> listener, Runnable action) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, eventType, listener);
        try {
            action.run();
        } finally {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    private static boolean isGrantRefused(ServerPlayer player, String skill, ApplicationType applicationType, long value) {
        return NeoForge.EVENT_BUS.post(new SkillGrantEvent.Pre(player, skill, applicationType, value)).isCanceled();
    }

    private static SkillGrantData grantDataOf(GameTestHelper helper, Optional<ItemStack> item) {
        ItemStack insignia = item.orElseThrow(() -> new GameTestAssertException("Expected an insignia to be built"));
        return SkillGrantData.of(insignia).orElseThrow(() -> new GameTestAssertException("Expected the insignia to carry PMMO Skill Books data"));
    }

    // Parsed the way a loot table file is, so this also checks that the function type is registered.
    private static LootItemFunction parseLootFunction(GameTestHelper helper, String json) {
        var parsed = LootItemFunctions.ROOT_CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
        helper.assertTrue(parsed.isSuccess(), "Could not read the loot function " + json);
        return parsed.getOrThrow();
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
