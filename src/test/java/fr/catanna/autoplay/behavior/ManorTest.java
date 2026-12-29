package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.prefab.PrefabRotation;
import fr.catanna.autoplay.behavior.ForemanTest.Yard;
import fr.catanna.autoplay.items.Cabin;
import fr.catanna.autoplay.items.Lot;
import fr.catanna.autoplay.items.Manor;
import fr.catanna.autoplay.items.Remodel;
import fr.catanna.autoplay.items.Timber;
import fr.catanna.autoplay.motion.PathFinder.Step;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.util.HashSet;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import org.joml.Vector3i;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Execution(ExecutionMode.CONCURRENT)
class ManorTest {
    private static final int LIMIT = 20_000;
    private static final Timber TIMBER = new Timber(new Cabin.Materials("Rock_Stone_Cobble", "Wood_Softwood_Planks",
        "Wood_Softwood_Planks", "Furniture_Crude_Door", "Furniture_Crude_Window", "Furniture_Crude_Bed"),
        "Wood_Hardwood_Decorative", "Wood_Hardwood_Roof", "Wood_Hardwood_Planks_Half", "Wood_Softwood_Stairs",
        "Rock_Stone_Cobble_Beam", "Wood_Softwood_Beam");

    private static Yard yard(IntBinaryOperator relief) {
        Yard yard = new Yard(relief);
        yard.me = new Step(-20, relief.applyAsInt(-20, 12), 12);
        return yard;
    }

    private static Lot.Land land(Yard yard) {
        return (x, y, z) -> {
            String block = yard.block(x, y, z);
            return block.isEmpty() ? Lot.Kind.OPEN : block.equals("Soil_Dirt") ? Lot.Kind.GROUND : Lot.Kind.BUILT;
        };
    }

    private static void finish(String label, Yard yard, Blueprint plan) {
        yard.bag.clear();
        yard.stock(plan);
        yard.bag.merge("Soil_Dirt", 200, Integer::sum);
        yard.jobs = 0;
        long start = System.nanoTime();
        Foreman foreman = yard.build(plan, 6 * plan.pieces().size());
        System.out.printf("%s pieces %d jobs %d left %d props %d %.1f ms/job%n", label, plan.pieces().size(),
            yard.jobs, foreman.remaining().size(), yard.props.size(), (System.nanoTime() - start) * 1e-6 / yard.jobs);
        ForemanTest.verify(yard, plan, foreman);
        assertEquals(Set.of(), foreman.stranded().stream().map(cell -> cell + " " + yard.block(cell.x, cell.y, cell.z))
            .collect(java.util.stream.Collectors.toSet()));
        plan.hollow().forEach(cell -> assertEquals("", yard.block(cell.x, cell.y, cell.z), "still full at " + cell));
    }

    private static Blueprint grow(Yard yard, Blueprint house, int level, boolean mirrored) {
        Remodel.Frame frame = Remodel.survey(house, TIMBER);
        assertNotNull(frame);
        if (level == 2 && mirrored) {
            frame = frame.flipped();
        }
        Remodel remodel = Remodel.merge(house, frame.place(TIMBER, level));
        assertNotNull(remodel);
        Set<Vector3i> own = house.occupied();
        Lot.Extension extension = Lot.extend(land(yard), Manor.design(TIMBER, level, frame.mirrored()), frame.turn(),
            frame.shift(), remodel.house(), own::contains);
        assertNotNull(extension);
        assertEquals(0, extension.obstacles().size());
        yard.relics.clear();
        yard.relics.putAll(remodel.relics());
        return extension.house();
    }

    @ParameterizedTest
    @CsvSource({"0,false,0", "1,true,0", "2,false,1", "3,true,2", "0,true,1"})
    void theHouseGrowsFromCabinToManor(int turn, boolean mirrored, int ground) {
        IntBinaryOperator relief = ground == 0 ? (x, z) -> 64
            : ground == 1 ? (x, z) -> 64 + Math.floorDiv(x, 9) : (x, z) -> 64 + Math.floorMod(x * 7 + z * 3, 3) / 2;
        Yard yard = yard(relief);
        Blueprint house = Manor.design(TIMBER, 1, false).placed(PrefabRotation.VALUES[turn], new Vector3i(0, 64, 0));
        if (ground == 0) {
            house = house.placed(PrefabRotation.ROTATION_0, new Vector3i(0, -1, 0));
        }
        house = Lot.extend(land(yard), Manor.design(TIMBER, 1, false), PrefabRotation.VALUES[turn],
            new Vector3i(0, ground == 0 ? 63 : 64, 0), house, cell -> false).house();
        finish("cabane " + turn, yard, house);
        for (int level = 2; level <= Manor.LAST; level++) {
            house = grow(yard, house, level, mirrored);
            finish(house.name() + " " + turn + " " + mirrored, yard, house);
        }
        assertEquals(4, Manor.fields(house).size());
    }

    @ParameterizedTest
    @CsvSource({"2,false", "3,true", "4,false"})
    void everyHouseCanAlsoBeBuiltFromNothing(int level, boolean mirrored) {
        Yard yard = yard((x, z) -> 64);
        finish("neuf " + level, yard, Manor.design(TIMBER, level, mirrored).placed(PrefabRotation.ROTATION_0,
            new Vector3i(0, 63, 0)));
    }

    @Test
    void theOldPlainCabinGrowsToo() {
        Yard yard = yard((x, z) -> 64);
        Blueprint cabin = Cabin.design(TIMBER.basics()).placed(PrefabRotation.ROTATION_90, new Vector3i(0, 63, 0));
        finish("ancienne cabane", yard, cabin);
        finish("agrandie", yard, grow(yard, cabin, 2, false));
    }

    @Test
    void benchesAndChestsNeverMove() {
        for (int level = 2; level <= Manor.LAST; level++) {
            for (boolean mirrored : new boolean[] {false, true}) {
                Blueprint before = Manor.design(TIMBER, level - 1, mirrored);
                Remodel remodel = Remodel.merge(before, Manor.design(TIMBER, level, mirrored));
                assertNotNull(remodel);
                remodel.relics().values().forEach(item ->
                    assertFalse(item.contains("Bench_") || item.contains("Chest") || item.contains("Bed"), item));
            }
        }
    }

    @Test
    void nothingOverlapsAndEveryFixtureStandsOnAFloor() {
        for (int level = 1; level <= Manor.LAST; level++) {
            for (boolean mirrored : new boolean[] {false, true}) {
                Blueprint house = Manor.design(TIMBER, level, mirrored);
                Set<Vector3i> taken = new HashSet<>();
                house.pieces().forEach(piece -> {
                    assertTrue(taken.add(piece.cell()), piece.toString());
                    piece.covers().forEach(cover -> assertTrue(taken.add(cover), piece.toString()));
                });
                house.hollow().forEach(cell -> assertFalse(taken.contains(cell)));
                Set<Vector3i> cubes = new HashSet<>();
                house.pieces().stream().filter(Piece::cube).forEach(piece -> cubes.add(piece.cell()));
                for (Piece piece : house.pieces()) {
                    if (piece.fitting() && !piece.opening()) {
                        assertTrue(cubes.contains(new Vector3i(piece.cell()).sub(0, 1, 0)), piece.toString());
                    }
                }
            }
        }
    }
}
