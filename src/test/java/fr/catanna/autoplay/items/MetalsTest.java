package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;

class MetalsTest {
    private static final int MAX_STEPS = 3000;
    private static final GameData DATA = GameData.load();
    private static final int POCKETS = 9 + 36;

    private final Wanderer bot = new Wanderer(DATA);
    private final List<String> done = new ArrayList<>();
    private Predicate<MaterialQuantity> elusive = material -> false;
    private Predicate<MaterialQuantity> hopeless = material -> false;

    private Planner planner() {
        return new Planner(DATA, bot, new Prospects(material -> 0, elusive, hopeless, bot.zone));
    }

    private Plan run() {
        Set<String> seen = new HashSet<>();
        for (int count = 0; count < MAX_STEPS; count++) {
            Plan plan = planner().next(Goals.PROGRESSION);
            if (plan == null) {
                return null;
            }
            assertTrue(seen.add(bot.zone + " " + plan.step() + bot.bag + bot.camps()), () -> "boucle : " + plan.step() + bot.diary);
            List<String> before = new ArrayList<>(planner().open(Goals.PROGRESSION));
            bot.diary.add("z%d %s <- %s".formatted(bot.zone, brief(plan.step()), plan.reasons().getFirst()));
            if (!bot.perform(plan.step())) {
                return plan;
            }
            before.removeAll(planner().open(Goals.PROGRESSION));
            done.addAll(before);
        }
        throw new AssertionError("jamais fini : " + bot.diary.subList(MAX_STEPS - 40, MAX_STEPS));
    }

    private static String brief(Step step) {
        return switch (step) {
            case Step.Gather gather -> "recolte " + gather.missing() + " " + GameData.key(gather.material());
            case Step.Hunt hunt -> "chasse " + hunt.missing() + " " + GameData.key(hunt.material());
            case Step.Seek seek -> "cherche " + seek.missing() + " " + GameData.key(seek.material());
            case Step.Craft craft -> "fabrique " + craft.formula().output();
            case Step.Smelt smelt -> "fond " + smelt.times() + " " + smelt.formula().output();
            case Step.Upgrade upgrade -> "ameliore " + upgrade.station();
            case Step.Return back -> "rentre a " + back.station();
            case Step.Place place -> "pose " + place.item();
            case Step.Collect collect -> "vide " + collect.station();
        };
    }

    private Plan plan() {
        return planner().next(Goals.PROGRESSION);
    }

    private void equip(String... items) {
        for (String item : items) {
            bot.bag.merge(item, 1, Integer::sum);
        }
    }

    @Test
    void onlyVoidheartStandsBeforeTheLastPieceOfAdamantite() throws IOException {
        Plan stuck = run();
        assertEquals(Goals.TROPHY, GameData.key(((Step.Hunt) stuck.step()).material()));
        assertEquals(List.of("Bench_Armour niveau 3", "Armor_Adamantite_Chest", "Armor_Adamantite_Legs",
            "Armor_Adamantite_Head", "Armor_Adamantite_Hands"), planner().open(Goals.PROGRESSION));
        bot.bag.put(Goals.TROPHY, 3);
        assertNull(run());
        Files.writeString(Path.of("build/metals-order.txt"), String.join("\n", bot.diary) + "\n\nordre " + done
            + "\nzones " + bot.travels + "\nreste " + bot.surplus() + "\nchasses " + bot.kills
            + "\npiles au plus " + bot.crowded + "\nfautes " + bot.faults + "\n");
        assertEquals(List.of(), planner().open(Goals.PROGRESSION));
        assertEquals("Armor_Adamantite_Hands", done.getLast());
        assertEquals(List.of(), bot.faults);
        assertEquals(List.of(1, 3, 1, 2, 1, 4, 1), bot.travels);
        assertTrue(bot.crowded <= POCKETS, () -> "sac deborde : " + bot.crowded);
        bot.surplus().forEach((item, left) -> assertFalse(item.startsWith(Goals.MINED), () -> left + " " + item));
    }

    @Test
    void everyMaterialHasALivingSource() {
        List<String> orphans = DATA.items().stream().filter(item -> !DATA.veins.containsKey(item)
            && DATA.droppers(item).stream().allMatch(creature -> creature.zones().isEmpty())).toList();
        assertEquals(List.of(Goals.TROPHY), orphans);
    }

    @Test
    void homelandsMatchTheGameFiles() {
        for (String item : DATA.items()) {
            Set<Integer> zones = new HashSet<>();
            DATA.droppers(item).forEach(creature -> zones.addAll(creature.zones()));
            if (DATA.veins.containsKey(item)) {
                zones.addAll(DATA.veins.get(item).zones());
            }
            assertEquals(zones.size() == 1 ? zones.iterator().next() : Homeland.ANYWHERE,
                Homeland.ZONES.getOrDefault(item, Homeland.ANYWHERE), item + zones);
        }
        assertTrue(DATA.items().containsAll(Homeland.ZONES.keySet()));
    }

    @Test
    void onlyAdamantiteAsksForABetterPickaxe() {
        assertEquals("Tool_Pickaxe_Thorium", DATA.tool(new MaterialQuantity("Ore_Adamantite", null, null, 1, null)));
        assertNull(DATA.tool(new MaterialQuantity("Ore_Cobalt", null, null, 1, null)));
    }

    @Test
    void neverMinesAdamantiteWithoutTheRightPickaxe() {
        run();
        bot.zone = 4;
        bot.place = 4 * Wanderer.ZONE_WIDTH;
        bot.bag.keySet().removeIf(item -> item.startsWith("Tool_Pickaxe_") || item.contains("Adamantite"));
        equip("Tool_Pickaxe_Iron");
        bot.settle("Furnace", 1);
        Plan plan = planner().make("Ingredient_Bar_Adamantite", 1);
        assertTrue(plan.reasons().contains("Tool_Pickaxe_Thorium"), plan::toString);
    }

    @Test
    void rebuildsACheapWorkshopInsteadOfWalkingBackToAFarOne() {
        equip("Tool_Hatchet_Copper", "Tool_Pickaxe_Copper", "Weapon_Sword_Copper", "Weapon_Daggers_Copper",
            "Weapon_Shortbow_Crude", "Armor_Copper_Chest", "Armor_Copper_Legs", "Armor_Copper_Head", "Armor_Copper_Hands");
        bot.bag.putAll(Map.of("Ingredient_Bar_Iron", 5, "Ingredient_Hide_Light", 5));
        for (int level = 1; level <= 2; level++) {
            bot.settle("Tannery", level);
            bot.settle("Workbench", level);
        }
        bot.place += 896;
        List<Step> steps = new ArrayList<>();
        while (!bot.owns("Tool_Pickaxe_Iron")) {
            Step step = plan().step();
            steps.add(step);
            assertTrue(bot.perform(step), step::toString);
        }
        assertTrue(steps.stream().noneMatch(Step.Return.class::isInstance), steps::toString);
        assertTrue(steps.stream().noneMatch(Step.Upgrade.class::isInstance), steps::toString);
        assertTrue(steps.stream().anyMatch(step -> step instanceof Step.Place place
            && place.item().equals("Bench_Tannery")), steps::toString);
        assertEquals(List.of(), bot.faults);
    }

    @Test
    void gathersForEveryWornPieceInOneTrip() {
        bot.settle("Workbench", 1);
        int single = asked(Mender.order(planner(), 1).step());
        assertEquals(3 * single, asked(Mender.order(planner(), 3).step()));
    }

    private static int asked(Step step) {
        return switch (step) {
            case Step.Gather gather -> gather.missing();
            case Step.Hunt hunt -> hunt.missing();
            default -> throw new AssertionError(step);
        };
    }

    @Test
    void makesThoriumGearOnlyFromWhatItAlreadyCarries() {
        bot.settle("Workbench", 2);
        assertFalse(planner().open(Goals.PROGRESSION).contains("Tool_Pickaxe_Thorium"));
        DATA.formula("Tool_Pickaxe_Thorium").inputs()
            .forEach(input -> bot.bag.put(GameData.key(input), input.getQuantity()));
        assertTrue(planner().open(Goals.PROGRESSION).contains("Tool_Pickaxe_Thorium"));
    }

    @Test
    void keepsAWorkshopThatIsCloseEnough() {
        bot.settle("Tannery", 1);
        bot.place += 780;
        assertTrue(bot.placed("Tannery"));
        bot.place += 40;
        assertFalse(bot.placed("Tannery"));
    }

    @Test
    void aFullGameBagIsTurnedIntoArmorBeforeHuntingMore() {
        equip("Tool_Hatchet_Copper", "Tool_Pickaxe_Iron", "Weapon_Sword_Crude", "Weapon_Daggers_Iron",
            "Weapon_Shortbow_Copper", "Armor_Copper_Chest", "Armor_Copper_Legs", "Armor_Copper_Head", "Armor_Copper_Hands");
        for (String station : List.of("Workbench", "Furnace", "Tannery", "Armor_Bench", "Weapon_Bench")) {
            bot.settle(station, 1);
        }
        bot.bag.putAll(Map.of("Ingredient_Hide_Light", 54, "Ingredient_Leather_Light", 3, "Ingredient_Bar_Iron", 27,
            "Ore_Iron", 34, "Ingredient_Fabric_Scrap_Linen", 31, "Wood_Oak_Trunk", 46, "#Wood_Trunk", 46));
        for (String piece : List.of("_Chest", "_Legs", "_Head", "_Hands")) {
            String armor = "Armor_Iron" + piece;
            while (!bot.owns(armor)) {
                assertTrue(new Forecast(DATA, bot).supplied(armor), armor);
                Step step = planner().make(armor, 1).step();
                assertFalse(step instanceof Step.Hunt, step::toString);
                assertTrue(bot.perform(step), step::toString);
            }
        }
        assertEquals(List.of(), bot.faults);
    }

    @Test
    void wearsFullCobaltStartingFromNothing() {
        List<List<String>> cobalt = Goals.PROGRESSION.stream()
            .filter(goal -> goal.getFirst().startsWith("Armor_Cobalt")).toList();
        assertEquals(4, cobalt.size());
        for (int count = 0; count < MAX_STEPS && !planner().open(cobalt).isEmpty(); count++) {
            Plan plan = planner().next(Goals.PROGRESSION);
            bot.diary.add("z%d %s <- %s".formatted(bot.zone, brief(plan.step()), plan.reasons().getFirst()));
            assertTrue(bot.perform(plan.step()), plan::toString);
        }
        for (String piece : List.of("_Chest", "_Legs", "_Head", "_Hands")) {
            assertTrue(bot.owns("Armor_Cobalt" + piece), piece);
        }
        assertEquals(List.of(), bot.faults);
    }

    @Test
    void oneMissingMaterialNeverFreezesTheRestOfItsTier() {
        elusive = material -> "Ingredient_Sac_Venom".equals(material.getItemId());
        assertNull(run());
        assertTrue(done.contains("Bench_WorkBench niveau 2"));
        assertTrue(bot.owns("Tool_Pickaxe_Thorium"), done::toString);
        assertFalse(done.contains("Bench_Weapon niveau 2"));
        assertFalse(done.contains("Tool_Pickaxe_Cobalt"));
    }

    @Test
    void givesUpAnErrandOnlyWhenItIsHopeless() {
        elusive = material -> "Ingredient_Chitin_Sturdy".equals(material.getItemId());
        run();
        assertEquals(2, bot.zone);
        assertFalse(done.contains("Tool_Pickaxe_Thorium"));
        hopeless = elusive;
        run();
        assertTrue(done.contains("Tool_Hatchet_Adamantite"), done::toString);
    }

    @Test
    void sortingKeepsWhatTheBenchesWillAskFor() {
        List<Thrift.Want> wants = Wishes.of(DATA, planner().open(Goals.PROGRESSION),
            (material, item) -> item.equals(material.getItemId()));
        for (String item : List.of("Wood_Azure_Trunk", "Ingredient_Chitin_Sturdy", "Ingredient_Ice_Essence",
            "Ingredient_Void_Essence", "Ingredient_Fire_Essence", Goals.TROPHY)) {
            int kept = wants.stream().filter(want -> want.fits().test(item)).mapToInt(Thrift.Want::amount).sum();
            assertTrue(kept > 0, item);
        }
    }

    @Test
    void oreFoundOnlyInAChestIsUsedWithoutMining() {
        run();
        bot.bag.remove("Tool_Pickaxe_Cobalt");
        bot.bag.remove("Tool_Pickaxe_Adamantite");
        bot.bag.remove("Tool_Hatchet_Adamantite");
        equip("Tool_Pickaxe_Thorium");
        bot.bag.put("Ingredient_Leather_Heavy", 10);
        bot.bag.put("Ingredient_Fabric_Scrap_Cindercloth", 10);
        bot.bag.remove("Ingredient_Bar_Adamantite");
        bot.bag.remove("Ore_Adamantite");
        Reserves reserves = new Reserves(bot, material -> "Ore_Adamantite".equals(material.getItemId()) ? 8 : 0);
        Plan plan = new Planner(DATA, reserves, new Prospects(material -> 0, elusive, hopeless, bot.zone))
            .make("Tool_Pickaxe_Adamantite", 1);
        assertFalse(plan.step() instanceof Step.Gather gather && gather.material().getItemId() != null, plan::toString);
    }
}
