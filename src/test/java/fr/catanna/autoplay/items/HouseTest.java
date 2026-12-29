package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.prefab.PrefabRotation;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.io.StringReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;

class HouseTest {
    private static final Map<String, Formula> RECIPES = new HashMap<>();
    private static final Map<String, Set<String>> KINDS = Map.of(
        "Wood_Softwood_Trunk", Set.of("Wood_Beech_Trunk"),
        "Wood_Hardwood_Trunk", Set.of("Wood_Oak_Trunk"),
        "Wood_Trunk", Set.of("Wood_Beech_Trunk", "Wood_Oak_Trunk"),
        "Wood_Lightwood_Softwood", Set.of("Wood_Beech_Trunk", "Wood_Softwood_Planks"),
        "Wood_Hardwood", Set.of("Wood_Oak_Trunk", "Wood_Hardwood_Planks"),
        "Rock", Set.of("Rock_Stone_Cobble"));

    static {
        recipe("Wood_Softwood_Planks", 1, "Builders", 1, "Wood_Softwood_Trunk");
        recipe("Wood_Hardwood_Planks", 1, "Builders", 1, "Wood_Hardwood_Trunk");
        recipe("Furniture_Crude_Door", 1, "Builders", 2, "Wood_Lightwood_Softwood");
        recipe("Furniture_Village_Door", 1, "Builders", 2, "Wood_Hardwood");
        recipe("Furniture_Crude_Window", 2, "Builders", 1, "Wood_Lightwood_Softwood");
        recipe("Bench_Builders", 1, null, 6, "Wood_Trunk");
    }

    private static final Lore LORE = new Lore() {
        @Override
        public Formula formula(String item) {
            return RECIPES.get(item);
        }

        @Override
        public String stationItem(String station) {
            return "Bench_" + station;
        }

        @Override
        public String stationOf(String item) {
            return item.startsWith("Bench_") ? item.substring(6) : null;
        }

        @Override
        public boolean gatherable(MaterialQuantity material) {
            return material.getItemId() == null || material.getItemId().contains("Cobble")
                || material.getItemId().startsWith("Soil_") || material.getItemId().endsWith("_Trunk");
        }
    };

    private static void recipe(String output, int quantity, String station, int amount, String input) {
        RECIPES.put(output, new Formula(output, quantity, station, false,
            List.of(new MaterialQuantity(null, input, null, amount, null)), null));
    }

    private static boolean fits(MaterialQuantity material, String item) {
        return item.equals(material.getItemId())
            || KINDS.getOrDefault(String.valueOf(material.getResourceTypeId()), Set.of()).contains(item);
    }

    private static final class Pantry implements Supplies {
        final Map<String, Integer> held = new HashMap<>();
        final Set<String> stations = new HashSet<>();

        @Override
        public int count(MaterialQuantity material) {
            return held.entrySet().stream().filter(entry -> fits(material, entry.getKey()))
                .mapToInt(Map.Entry::getValue).sum();
        }

        @Override
        public boolean owns(String item) {
            return held.getOrDefault(item, 0) > 0;
        }

        @Override
        public boolean placed(String station) {
            return stations.contains(station);
        }
    }

    private static Piece piece(int x, String item) {
        return new Piece(new Vector3i(x, 64, 0), item, 0, List.of());
    }

    private static Bill.Order order(List<Piece> pieces, Pantry pantry, int bricks) {
        Bill bill = Bill.of(pieces);
        Lore lore = new Carpentry(LORE, List.copyOf(bill.items().keySet()),
            (material, item) -> item.endsWith("_Planks") && fits(material, item));
        return bill.next(lore, new Planner(lore, pantry), pantry, bricks, Set.of());
    }

    @Test
    void theMostCommonWoodDecidesTheCarpentry() {
        Map<String, Integer> stock = Map.of("Wood_Oak_Trunk", 30, "Wood_Beech_Trunk", 4);
        Set<String> items = new HashSet<>(RECIPES.keySet());
        items.addAll(List.of("Wood_Oak_Trunk", "Wood_Beech_Trunk", "Rock_Stone_Cobble"));
        Decor decor = Decor.choose(LORE, items, item -> stock.getOrDefault(item, 0), HouseTest::fits);
        assertEquals("Wood_Hardwood_Planks", decor.planks());
        assertEquals("Furniture_Village_Door", decor.door());
        assertNull(decor.window());
        assertNotNull(decor.cabin());
        assertNull(Decor.choose(LORE, items, item -> 0, HouseTest::fits));
    }

    @Test
    void theRoofIsOnlyWoodenWhenTheWoodIsAlreadyThere() {
        Set<String> items = new HashSet<>(RECIPES.keySet());
        items.addAll(List.of("Wood_Beech_Trunk", "Rock_Stone_Cobble"));
        assertEquals("Rock_Stone_Cobble",
            Decor.choose(LORE, items, item -> item.equals("Wood_Beech_Trunk") ? 12 : 0, HouseTest::fits).roof());
        assertEquals("Wood_Softwood_Planks",
            Decor.choose(LORE, items, item -> item.equals("Wood_Beech_Trunk") ? 70 : 0, HouseTest::fits).roof());
    }

    @Test
    void theRoofIsHardwoodThenRedwoodThenStone() {
        Decor decor = new Decor("Rock_Stone_Cobble", "Wood_Softwood_Planks", null, "Wood_Softwood_Planks",
            "Furniture_Crude_Door", null);
        assertEquals("Wood_Hardwood_Roof", decor.timber(null, item -> true).shingle());
        assertEquals("Wood_Hardwood_Decorative", decor.timber(null, item -> true).trim());
        assertEquals("Wood_Redwood_Roof", decor.timber(null, item -> !item.startsWith("Wood_Hardwood")).shingle());
        assertEquals("Rock_Stone_Cobble_Roof", decor.timber(null, item -> item.startsWith("Rock_")).shingle());
    }

    @Test
    void aGrowingHouseKeepsItsOwnMaterials() {
        Blueprint house = new Blueprint("cabane", List.of(piece(0, "Rock_Stone_Cobble"), piece(1, "Rock_Stone_Cobble"),
            piece(2, "Wood_Lightwood_Planks"), piece(3, "Wood_Redwood_Roof"), piece(4, "Furniture_Crude_Door")),
            Set.of(), List.of());
        Decor decor = Decor.of(house);
        assertEquals("Rock_Stone_Cobble", decor.stone());
        assertEquals("Wood_Lightwood_Planks", decor.planks());
        assertEquals("Wood_Redwood_Roof", decor.timber(house, item -> true).shingle());
        assertEquals("Rock_Stone_Cobble_Roof", decor.stopgap("Wood_Redwood_Roof"));
        assertNull(decor.stopgap("Rock_Stone_Cobble_Roof"));
        assertNull(decor.stopgap("Furniture_Crude_Door"));
    }

    @Test
    void theDoorIsMadeFromTrunksThroughTheBuildersBench() {
        Pantry pantry = new Pantry();
        List<Piece> pieces = List.of(piece(0, "Furniture_Crude_Door"), piece(1, "Wood_Softwood_Planks"));
        assertTrue(order(pieces, pantry, 0).plan().step() instanceof Step.Gather);
        pantry.held.put("Wood_Beech_Trunk", 6);
        assertEquals("Bench_Builders",
            ((Step.Craft) order(pieces, pantry, 0).plan().step()).formula().output());
        pantry.held.remove("Wood_Beech_Trunk");
        pantry.stations.add("Builders");
        Step.Gather logs = (Step.Gather) order(pieces, pantry, 0).plan().step();
        assertEquals("Wood_Softwood_Trunk", logs.material().getResourceTypeId());
        pantry.held.put("Wood_Beech_Trunk", 6);
        assertEquals("Wood_Softwood_Planks",
            ((Step.Craft) order(pieces, pantry, 0).plan().step()).formula().output());
        pantry.held.put("Wood_Softwood_Planks", 2);
        assertEquals("Furniture_Crude_Door",
            ((Step.Craft) order(pieces, pantry, 0).plan().step()).formula().output());
    }

    @Test
    void stoneIsGatheredThenDirtForTheScaffold() {
        Pantry pantry = new Pantry();
        List<Piece> pieces = List.of(piece(0, "Rock_Stone_Cobble"), piece(1, "Rock_Stone_Cobble"));
        assertEquals(new Step.Gather(Bill.exactly("Rock_Stone_Cobble"), 2), order(pieces, pantry, 0).plan().step());
        pantry.held.put("Rock_Stone_Cobble", 2);
        assertEquals(new Step.Gather(Bill.exactly("Soil_Dirt"), 16), order(pieces, pantry, 2).plan().step());
        assertNull(order(pieces, pantry, 18));
        assertEquals(List.of(), Bill.of(pieces).carry(pantry));
    }

    @Test
    void somethingImpossibleIsNamedWithoutAPlan() {
        Bill.Order order = order(List.of(piece(0, "Furniture_Unknown_Shelf")), new Pantry(), 40);
        assertEquals("Furniture_Unknown_Shelf", order.item());
        assertNull(order.plan());
    }

    @Test
    void replacementsKeepTheShape() {
        Palette palette = new Palette("Rock_Stone_Cobble", "Wood_Softwood_Planks", "Wood_Beech_Trunk",
            "Furniture_Crude_Door", "Furniture_Crude_Window", Set.of("Wood_Softwood_Roof", "Rock_Stone_Cobble_Stairs",
                "Furniture_Crude_Stool")::contains);
        assertEquals("Wood_Softwood_Roof", palette.substitute("*Wood_Hardwood_Roof_State_Definitions_Corner"));
        assertEquals("Wood_Softwood_Planks", palette.substitute("Wood_Darkwood_Planks"));
        assertEquals("Wood_Beech_Trunk", palette.substitute("Wood_Oak_Trunk"));
        assertEquals("Rock_Stone_Cobble", palette.substitute("Rock_Basalt_Brick"));
        assertEquals("Rock_Stone_Cobble_Stairs", palette.substitute("Rock_Shale_Cobble_Stairs"));
        assertNull(palette.substitute("Wood_Hardwood_Fence"));
        assertEquals("Furniture_Crude_Door", palette.substitute("Furniture_Tavern_Door"));
        assertEquals("Furniture_Crude_Stool", palette.substitute("Furniture_Village_Stool"));
        assertEquals(Chests.ITEM, palette.substitute("Furniture_Village_Chest_Large"));
        assertNull(palette.substitute("Furniture_Village_Bed"));
        assertNull(palette.substitute("Plant_Grass"));
        assertEquals(Blueprint.ANY, palette.substitute("Soil_Dirt"));
    }

    @Test
    void aPrefabKeepsItsFillersItsAirAndItsBed() {
        String source = """
            {"version":8,"anchorX":0,"anchorY":5,"anchorZ":0,"blocks":[
            {"x":0,"y":4,"z":0,"name":"Soil_Dirt"},
            {"x":0,"y":5,"z":0,"name":"Soil_Grass"},
            {"x":0,"y":6,"z":0,"name":"Furniture_Tavern_Door","rotation":1},
            {"x":0,"y":7,"z":0,"name":"Furniture_Tavern_Door","rotation":1,"filler":1024},
            {"x":1,"y":6,"z":0,"name":"Empty"},
            {"x":2,"y":6,"z":0,"name":"Furniture_Village_Bed"},
            {"x":2,"y":6,"z":1,"name":"Furniture_Village_Bed","filler":32}]}""";
        Palette palette = new Palette("Rock_Stone_Cobble", "Wood_Softwood_Planks", "Wood_Beech_Trunk",
            "Furniture_Crude_Door", "Furniture_Crude_Window", item -> false);
        Blueprint house = Prefab.read("essai", new StringReader(source), palette::substitute);
        assertEquals(List.of(new Piece(new Vector3i(0, 0, 0), Blueprint.ANY, 0, List.of()),
            new Piece(new Vector3i(0, 1, 0), "Furniture_Crude_Door", 1, List.of(new Vector3i(0, 2, 0)))),
            house.pieces());
        assertEquals(List.of(new Vector3i(2, 1, 0), new Vector3i(2, 1, 1)), house.berth());
        assertEquals(Set.of(new Vector3i(1, 1, 0), new Vector3i(2, 1, 0), new Vector3i(2, 1, 1)), house.hollow());
    }

    @Test
    void turningMovesTheCoveredCellsLikeTheGame() {
        Blueprint furnace = new Blueprint("four", List.of(
            new Piece(new Vector3i(), "Bench_Furnace", 0, List.of(new Vector3i(-1, 0, 0)))), Set.of(), List.of());
        Piece quarter = furnace.placed(PrefabRotation.ROTATION_90, new Vector3i()).pieces().getFirst();
        assertEquals(1, quarter.rotation());
        assertEquals(List.of(new Vector3i(0, 0, 1)), quarter.covers());
        Piece half = furnace.placed(PrefabRotation.ROTATION_180, new Vector3i()).pieces().getFirst();
        assertEquals(2, half.rotation());
        assertEquals(List.of(new Vector3i(1, 0, 0)), half.covers());
    }

    @Test
    void theCabinHasEverythingAndRoomForABed() {
        Cabin.Materials bare = new Cabin.Materials("S", "P", "P", "X_Door", "X_Window", null);
        Blueprint cabin = Cabin.design(bare);
        assertEquals(2, cabin.bill().get(Chests.ITEM));
        assertEquals(2, cabin.bill().get("Furniture_Crude_Torch"));
        assertEquals(1, cabin.bill().get("Bench_WorkBench"));
        assertEquals(1, cabin.bill().get("Bench_Furnace"));
        assertEquals(1, cabin.bill().get("X_Door"));
        Set<Vector3i> taken = new HashSet<>();
        cabin.pieces().forEach(piece -> {
            assertTrue(taken.add(piece.cell()));
            piece.covers().forEach(cover -> assertTrue(taken.add(cover)));
        });
        Vector3i head = cabin.berth().getFirst();
        for (int along = 0; along < 3; along++) {
            Vector3i cell = new Vector3i(head.x, head.y, head.z + along);
            assertFalse(taken.contains(cell));
            assertTrue(taken.contains(new Vector3i(cell.x, cell.y - 1, cell.z)));
            assertTrue(taken.contains(new Vector3i(cell.x + 1, cell.y, cell.z)));
        }
    }

    @Test
    void theHouseAvoidsWaterAndOtherBuildings() {
        Blueprint cabin = Cabin.design(new Cabin.Materials("S", "P", "P", "X_Door", "X_Window", null));
        assertNull(Lot.find((x, y, z) -> y < 64 ? Lot.Kind.FLUID : Lot.Kind.OPEN, cabin, new Vector3i(0, 64, 0)));
        Lot lot = Lot.find((x, y, z) -> y < 64 ? x < 4 ? Lot.Kind.FLUID : Lot.Kind.GROUND
            : y == 64 && x == 9 ? Lot.Kind.BUILT : Lot.Kind.OPEN, cabin, new Vector3i(0, 64, 0));
        assertNotNull(lot);
        assertTrue(lot.house().box().min().x > 9);
        assertEquals(63, lot.house().box().min().y);
        assertNull(Lot.find((x, y, z) -> y < 64 + 3 * x ? Lot.Kind.GROUND : Lot.Kind.OPEN, cabin,
            new Vector3i(0, 64, 0)));
    }
}
