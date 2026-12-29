package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TinkeringTest {
    private static final String SCRAPS = "Ingredient_Scraps";
    private static final String GADGET = "Ingredient_Gadget_Assembly";
    private static final String CRYSTAL = "Ingredient_Crystal_Void";
    private static final String HEART = "Ingredient_Voidheart";
    private static final String EMBER = "Ingredient_Enkindled_Resource";
    private static final String DEEP = "Ingredient_Deep_Resource";
    private static final String SILK = "Ingredient_Spider_Silk";
    private static final String HIDE = "Ingredient_Voidtaken_Grizzly_Hide";
    private static final List<String> BOTH = List.of(Contraptions.PACK, Contraptions.KIT);

    private final Map<String, Integer> stock = new HashMap<>();
    private final Set<String> repaired = new HashSet<>();
    private final Map<String, Tinkering.Design> designs = Map.of(
        GADGET, design(GADGET, 1, List.of("power"), item(SCRAPS, 25), item(CRYSTAL, 2)),
        Contraptions.KIT, design(Contraptions.KIT, 2, List.of("power", "c"),
            item(SCRAPS, 30), item(GADGET, 3), item(SILK, 2), item(DEEP, 1)),
        Contraptions.PACK, design(Contraptions.PACK, 1, List.of("power", "c"),
            item(SCRAPS, 150), item(SILK, 10), item(HIDE, 1)));
    private final Tinkering tinkering = new Tinkering(List.of(
        new Tinkering.Device("Generator", "power", List.of(), List.of("power"), List.of(item(SCRAPS, 10))),
        new Tinkering.Device("Bench_C", "c", List.of("power"), List.of("c"),
            List.of(item(SCRAPS, 75), item(HEART, 3), item(EMBER, 2), item(DEEP, 1)))),
        designs::get, device -> repaired.contains(device.key()));

    private static MaterialQuantity item(String id, int quantity) {
        return new MaterialQuantity(id, null, null, quantity, null);
    }

    private static Tinkering.Design design(String output, int quantity, List<String> tags, MaterialQuantity... inputs) {
        return new Tinkering.Design(
            new Formula(output, quantity, Laboratory.STATION, false, List.of(inputs), null), tags);
    }

    private int held(String item) {
        return stock.getOrDefault(item, 0);
    }

    private static List<String> names(Tinkering.Order order) {
        return order.tasks().stream().map(task -> switch (task) {
            case Tinkering.Task.Repair repair -> repair.device().block();
            case Tinkering.Task.Make make -> make.formula().output();
        }).toList();
    }

    @Test
    void repairsPowerThenRecipesThenMakesThePack() {
        stock.putAll(Map.of(SCRAPS, 235, HEART, 3, EMBER, 2, DEEP, 1, SILK, 10, HIDE, 1));
        Tinkering.Order order = tinkering.choose(BOTH, this::held);
        assertEquals(List.of("Generator", "Bench_C", Contraptions.PACK), names(order));
        assertEquals(235, order.materials().get(SCRAPS));
    }

    @Test
    void oneMissingScrapCancelsTheTrip() {
        stock.putAll(Map.of(SCRAPS, 234, HEART, 3, EMBER, 2, DEEP, 1, SILK, 10, HIDE, 1));
        assertNull(tinkering.choose(BOTH, this::held));
    }

    @Test
    void assemblesTheMissingGadgetsBeforeTheKit() {
        repaired.addAll(Set.of("power", "c"));
        stock.putAll(Map.of(SCRAPS, 80, GADGET, 1, CRYSTAL, 4, SILK, 2, DEEP, 1));
        Tinkering.Order order = tinkering.choose(List.of(Contraptions.KIT), this::held);
        assertEquals(List.of(GADGET, GADGET, Contraptions.KIT), names(order));
        assertEquals(Map.of(SCRAPS, 80, GADGET, 1, CRYSTAL, 4, SILK, 2, DEEP, 1), order.materials());
    }

    @Test
    void theKitNeverEatsWhatThePackAwaits() {
        repaired.addAll(Set.of("power", "c"));
        stock.putAll(Map.of(SCRAPS, 100, GADGET, 3, SILK, 12, DEEP, 1));
        assertNull(tinkering.choose(BOTH, this::held));
        assertNotNull(tinkering.choose(List.of(Contraptions.KIT), this::held));
        stock.put(SCRAPS, 180);
        assertEquals(List.of(Contraptions.KIT), names(tinkering.choose(BOTH, this::held)));
    }

    @Test
    void preparesOnlyWhatItCanPay() {
        stock.put(SCRAPS, 9);
        assertTrue(tinkering.prepare(Contraptions.PACK, this::held).tasks().isEmpty());
        stock.put(SCRAPS, 60);
        Tinkering.Order order = tinkering.prepare(Contraptions.PACK, this::held);
        assertEquals(List.of("Generator"), names(order));
        assertEquals(Map.of(SCRAPS, 10), order.materials());
        repaired.add("power");
        assertTrue(tinkering.prepare(Contraptions.PACK, this::held).tasks().isEmpty());
    }

    @Test
    void theBillCountsEachRepairOnceAndDropsWhatIsDone() {
        Map<String, Integer> bill = tinkering.bill(BOTH);
        assertEquals(10 + 75 + 150 + 30 + 3 * 25, bill.get(SCRAPS));
        assertEquals(3, bill.get(GADGET));
        assertEquals(2, bill.get(DEEP));
        assertFalse(bill.containsKey(Contraptions.KIT));
        repaired.addAll(Set.of("power", "c"));
        assertEquals(255, tinkering.bill(BOTH).get(SCRAPS));
        assertNull(tinkering.bill(BOTH).get(HEART));
    }

    @Test
    void anUnknownDesignIsNeverPossible() {
        assertNull(tinkering.choose(List.of("Glider_Scrap"), this::held));
        assertTrue(tinkering.prepare("Glider_Scrap", this::held).tasks().isEmpty());
    }

    @Test
    void wishesFollowThePackSizeAndTheDistance() {
        assertEquals(BOTH, Contraptions.wishes(true, 0, 0));
        assertEquals(List.of(Contraptions.PACK), Contraptions.wishes(true, 0, 900));
        assertEquals(List.of(Contraptions.KIT), Contraptions.wishes(false, 1, 50));
        assertTrue(Contraptions.wishes(false, 2, 0).isEmpty());
    }
}
