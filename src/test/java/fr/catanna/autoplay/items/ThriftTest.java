package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ThriftTest {
    private static final List<Thrift.Want> WANTS = List.of(
        new Thrift.Want("Trunk"::equals, 30), new Thrift.Want("Dirt"::equals, 40));

    private static Thrift.Holding held(int slot, String item, int quantity, Thrift.Worth worth) {
        return new Thrift.Holding((short) slot, item, quantity, worth);
    }

    private static final List<Thrift.Holding> BAG = List.of(
        held(0, "Pickaxe", 1, Thrift.Worth.GEAR),
        held(1, "Broken", 1, Thrift.Worth.WORN),
        held(2, "Trunk", 25, Thrift.Worth.GOODS),
        held(3, "Trunk", 20, Thrift.Worth.GOODS),
        held(4, "Trunk", 5, Thrift.Worth.GOODS),
        held(5, "Dirt", 100, Thrift.Worth.JUNK),
        held(6, "Dirt", 60, Thrift.Worth.JUNK),
        held(7, "Ore", 25, Thrift.Worth.SUPPLY),
        held(8, "Apple", 3, Thrift.Worth.SUPPLY),
        held(9, "Flower", 8, Thrift.Worth.GOODS));

    private static Map<Integer, Thrift.Fate> sort(Thrift.Depot depot, int shortfall) {
        return Thrift.sort(BAG, WANTS, new Thrift.Rule(depot, shortfall, true, true)).stream().collect(
            Collectors.toMap(verdict -> (int) verdict.holding().slot(), Thrift.Verdict::fate));
    }

    private static List<Integer> slots(Map<Integer, Thrift.Fate> fates, Thrift.Fate fate) {
        return fates.entrySet().stream().filter(entry -> entry.getValue() == fate).map(Map.Entry::getKey)
            .sorted().toList();
    }

    @Test
    void withoutChestOnlyExcessJunkIsDropped() {
        Map<Integer, Thrift.Fate> fates = sort(Thrift.Depot.NONE, 99);
        assertEquals(List.of(6), slots(fates, Thrift.Fate.DROP));
        assertEquals(List.of(), slots(fates, Thrift.Fate.STORE));
    }

    @Test
    void chestTakesEverythingUnwanted() {
        Map<Integer, Thrift.Fate> fates = sort(Thrift.Depot.EVERYTHING, 0);
        assertEquals(List.of(1, 4, 6, 9), slots(fates, Thrift.Fate.STORE));
        assertEquals(List.of(), slots(fates, Thrift.Fate.DROP));
    }

    @Test
    void crowdedChestRefusesJunk() {
        Map<Integer, Thrift.Fate> fates = sort(Thrift.Depot.GOODS_ONLY, 0);
        assertEquals(List.of(1, 4, 9), slots(fates, Thrift.Fate.STORE));
        assertEquals(List.of(6), slots(fates, Thrift.Fate.DROP));
    }

    @Test
    void suppliesAreStoredOnlyUnderPressureAndGearNever() {
        assertEquals(List.of(1, 4, 6, 8, 9), slots(sort(Thrift.Depot.EVERYTHING, 5), Thrift.Fate.STORE));
        assertEquals(List.of(0, 2, 3, 5), slots(sort(Thrift.Depot.EVERYTHING, 99), Thrift.Fate.KEEP));
    }

    @Test
    void fullBagSacrificesOnlyTheSmallestUselessPiles() {
        assertEquals(List.of(1, 4, 6), slots(sort(Thrift.Depot.SACRIFICE, 3), Thrift.Fate.DROP));
        assertEquals(List.of(0, 2, 3, 5, 7, 8), slots(sort(Thrift.Depot.SACRIFICE, 99), Thrift.Fate.KEEP));
    }

    @Test
    void outclassedGearLeavesTheBagEvenWithoutChest() {
        List<Thrift.Holding> old = List.of(
            new Thrift.Holding((short) 0, "Armor_Copper_Chest", 1, Thrift.Worth.OUTCLASSED));
        assertEquals(Thrift.Fate.DROP, Thrift.sort(old, List.of(), new Thrift.Rule(Thrift.Depot.NONE, 0, true, true)).getFirst().fate());
        assertEquals(Thrift.Fate.STORE, Thrift.sort(old, List.of(), new Thrift.Rule(Thrift.Depot.EVERYTHING, 0, true, true)).getFirst().fate());
    }

    private static Thrift.Fate fate(Thrift.Worth worth, Thrift.Want want, Thrift.Rule rule) {
        return Thrift.sort(List.of(held(0, "Shadoweave", 4, worth)), List.of(want), rule).getFirst().fate();
    }

    @Test
    void distantNeedsWaitInTheBaseChestAndNowhereElse() {
        Thrift.Want later = new Thrift.Want("Shadoweave"::equals, 20, true);
        assertEquals(Thrift.Fate.STORE, fate(Thrift.Worth.GOODS, later, new Thrift.Rule(Thrift.Depot.EVERYTHING, 0, true, true)));
        assertEquals(Thrift.Fate.KEEP, fate(Thrift.Worth.GOODS, later, new Thrift.Rule(Thrift.Depot.EVERYTHING, 0, false, true)));
        assertEquals(Thrift.Fate.STORE, fate(Thrift.Worth.GOODS, later, new Thrift.Rule(Thrift.Depot.EVERYTHING, 1, false, true)));
        assertEquals(Thrift.Fate.KEEP, fate(Thrift.Worth.GOODS, later, new Thrift.Rule(Thrift.Depot.SACRIFICE, 9, true, true)));
    }

    @Test
    void nearNeedsStayInTheBagEvenAtHome() {
        assertEquals(Thrift.Fate.KEEP, fate(Thrift.Worth.GOODS, new Thrift.Want("Shadoweave"::equals, 20),
            new Thrift.Rule(Thrift.Depot.EVERYTHING, 99, true, true)));
    }

    @Test
    void treasuresAreThrownLastAndOnlyWithoutAnyChest() {
        List<Thrift.Holding> bag = List.of(held(0, "Voidheart", 1, Thrift.Worth.TREASURE),
            held(1, "Silk", 2, Thrift.Worth.TREASURE), held(2, "Flower", 30, Thrift.Worth.GOODS));
        for (boolean desperate : List.of(true, false)) {
            assertEquals(List.of(Thrift.Fate.DROP, Thrift.Fate.KEEP, Thrift.Fate.KEEP), Thrift.sort(bag, List.of(),
                new Thrift.Rule(Thrift.Depot.SACRIFICE, 5, true, desperate)).stream().map(Thrift.Verdict::fate).toList());
        }
        List<Thrift.Holding> rare = bag.subList(0, 2);
        assertEquals(1, Thrift.sort(rare, List.of(), new Thrift.Rule(Thrift.Depot.SACRIFICE, 5, true, true)).stream()
            .filter(verdict -> verdict.fate() == Thrift.Fate.DROP).count());
        assertEquals(0, Thrift.sort(rare, List.of(), new Thrift.Rule(Thrift.Depot.SACRIFICE, 5, true, false)).stream()
            .filter(verdict -> verdict.fate() == Thrift.Fate.DROP).count());
    }

    @Test
    void theNextTierIsNearAndTheOneAfterIsDistant() {
        Horizon horizon = Horizon.of(List.of("Tool_Pickaxe_Iron", "Bench_WorkBench niveau 2", "Tool_Pickaxe_Cobalt",
            "Tool_Pickaxe_Adamantite"));
        assertEquals(List.of("Tool_Pickaxe_Iron", "Bench_WorkBench niveau 2"), horizon.near());
        assertEquals(List.of("Tool_Pickaxe_Cobalt", "Tool_Pickaxe_Adamantite"), horizon.distant());
    }
}
