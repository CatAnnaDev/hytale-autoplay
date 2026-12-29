package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.server.core.prefab.PrefabRotation;
import fr.catanna.autoplay.items.Cabin;
import fr.catanna.autoplay.items.Lot;
import fr.catanna.autoplay.items.Palette;
import fr.catanna.autoplay.items.Prefab;
import fr.catanna.autoplay.items.Toolkit;
import fr.catanna.autoplay.motion.PathFinder;
import fr.catanna.autoplay.motion.PathFinder.Step;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Grasp;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Terrain;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;
import java.util.zip.ZipFile;
import org.joml.Vector3i;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

@Execution(ExecutionMode.CONCURRENT)
class ForemanTest {
    private static final Path ASSETS = Path.of(System.getProperty("user.home"),
        "Library/Application Support/Hytale/install/release/package/game/latest/Assets.zip");
    private static final String AIR = "";
    private static final String DIRT = "Soil_Dirt";
    private static final String STONE = "Rock_Stone_Cobble";
    private static final int LIMIT = 20_000;

    static final class Yard implements Grounds, Terrain {
        final Map<Vector3i, String> blocks = new HashMap<>();
        final Map<Vector3i, Integer> turns = new HashMap<>();
        final Map<String, Integer> bag = new HashMap<>();
        final Set<Vector3i> props = new HashSet<>();
        final Map<Vector3i, String> relics = new HashMap<>();
        final IntBinaryOperator relief;
        Step me;
        int jobs;

        Yard(IntBinaryOperator relief) {
            this.relief = relief;
        }

        String block(int x, int y, int z) {
            String laid = blocks.get(new Vector3i(x, y, z));
            return laid != null ? laid : y < relief.applyAsInt(x, z) ? DIRT : AIR;
        }

        @Override
        public Cell at(int x, int y, int z) {
            String block = block(x, y, z);
            return block.isEmpty() || block.contains("Torch") ? Cell.OPEN
                : block.endsWith("_Door") ? Cell.DOOR : Cell.SOLID;
        }

        @Override
        public Ground at(Vector3i cell) {
            String block = block(cell.x, cell.y, cell.z);
            return block.isEmpty() ? Ground.FREE
                : relic(cell) || block.equals(DIRT) || props.contains(cell) ? Ground.LOOSE : Ground.FOREIGN;
        }

        @Override
        public boolean relic(Vector3i cell) {
            return block(cell.x, cell.y, cell.z).equals(relics.get(cell));
        }

        @Override
        public boolean bears(Vector3i cell) {
            return Toolkit.precious(block(cell.x, cell.y + 1, cell.z));
        }

        @Override
        public boolean matches(Piece piece) {
            Vector3i cell = piece.cell();
            return piece.loose() ? at(cell.x, cell.y, cell.z).solid()
                : block(cell.x, cell.y, cell.z).equals(piece.item()) && turns.getOrDefault(cell, 0) == piece.rotation();
        }

        @Override
        public boolean rests(Piece piece) {
            return !piece.fitting() || piece.door() || piece.item().endsWith("_Window")
                || at(piece.cell().x, piece.cell().y - 1, piece.cell().z).solid();
        }

        @Override
        public boolean supplied(String item) {
            return bag.getOrDefault(item.equals(Blueprint.ANY) ? DIRT : item, 0) > 0;
        }

        @Override
        public int bricks() {
            return bag.getOrDefault(DIRT, 0);
        }

        void stock(Blueprint plan) {
            bag.putAll(plan.bill());
            bag.merge(DIRT, 60, Integer::sum);
        }

        void spend(String item) {
            assertTrue(bag.merge(item, -1, Integer::sum) >= 0, "lays more " + item + " than it has");
        }

        void perform(Foreman foreman, Foreman.Job job) {
            jobs++;
            if (!me.equals(job.stand())) {
                assertNotNull(foreman.way(me, job.stand()), "no way to " + job);
                me = job.stand();
            }
            Vector3i cell = job.cell();
            double x = me.x() + 0.5;
            double y = me.y() + Self.EYE_HEIGHT;
            double z = me.z() + 0.5;
            switch (job.kind()) {
                case DIG -> {
                    assertNotNull(Grasp.surface(this, x, y, z, cell, 4), "cannot touch " + job);
                    String block = block(cell.x, cell.y, cell.z);
                    assertTrue(block.equals(DIRT) || props.contains(cell) || relic(cell), "digs " + block);
                    assertFalse(bears(cell), "digs under " + block(cell.x, cell.y + 1, cell.z));
                    blocks.put(cell, AIR);
                    props.remove(cell);
                    bag.merge(block, 1, Integer::sum);
                }
                case LAY -> {
                    Piece piece = job.piece();
                    assertNotNull(Grasp.anchor(this, x, y, z, cell, 4), "cannot place " + job);
                    String item = piece.loose() ? DIRT : piece.item();
                    spend(item);
                    put(cell, item);
                    turns.put(cell, piece.rotation());
                    piece.covers().forEach(cover -> put(cover, item));
                }
                case RAISE -> {
                    spend(DIRT);
                    put(cell, DIRT);
                    props.add(cell);
                    me = new Step(me.x(), me.y() + 1, me.z());
                    assertEquals(Cell.OPEN, at(me.x(), me.y() + 1, me.z()));
                }
                case LACK, DONE -> throw new IllegalStateException(job.toString());
            }
            for (int fall = 0; !at(me.x(), me.y() - 1, me.z()).solid(); fall++) {
                assertTrue(fall < 3, "falls at " + me);
                me = new Step(me.x(), me.y() - 1, me.z());
            }
        }

        private void put(Vector3i cell, String item) {
            assertEquals(AIR, block(cell.x, cell.y, cell.z));
            assertFalse(cell.x == me.x() && cell.z == me.z() && (cell.y == me.y() || cell.y == me.y() + 1)
                && !item.equals(DIRT), "builds inside itself");
            blocks.put(cell, item);
        }

        Foreman build(Blueprint plan, int limit) {
            Foreman foreman = new Foreman(this, this, plan, props, false);
            for (int turn = 0; turn < limit; turn++) {
                Foreman.Job job = foreman.next(me);
                if (job.kind() == Foreman.Kind.DONE) {
                    return foreman;
                }
                assertFalse(job.kind() == Foreman.Kind.LACK, () -> "lacks materials, remaining " + foreman.remaining());
                perform(foreman, job);
            }
            return foreman;
        }

        boolean escapes(Blueprint plan) {
            return new PathFinder((Terrain) this).nearest(me.x(), me.y(), me.z(),
                step -> !plan.box().over(step.x(), step.z(), 3)) != null;
        }
    }

    static Blueprint cabin() {
        return Cabin.design(new Cabin.Materials(STONE, "Wood_Softwood_Planks", "Wood_Softwood_Planks",
            "Furniture_Crude_Door", "Furniture_Crude_Window", "Furniture_Crude_Bed"));
    }

    private static Lot.Kind kind(Yard yard, int x, int y, int z) {
        return yard.block(x, y, z).isEmpty() ? Lot.Kind.OPEN : Lot.Kind.GROUND;
    }

    private static Blueprint settle(Yard yard, Blueprint plan) {
        Lot lot = Lot.find((x, y, z) -> kind(yard, x, y, z), plan, new Vector3i(0, 64, 0));
        assertNotNull(lot);
        yard.me = new Step(0, yard.relief.applyAsInt(0, 0), 0);
        if (lot.house().box().over(0, 0, 2)) {
            yard.me = new Step(-20, yard.relief.applyAsInt(-20, 0), 0);
        }
        return lot.house();
    }

    static void verify(Yard yard, Blueprint plan, Foreman foreman) {
        assertEquals(List.of(), foreman.remaining());
        assertEquals(Set.of(), yard.props);
        assertTrue(yard.escapes(plan), "trapped at " + yard.me);
    }

    @Test
    void cabinStandsInEveryDirection() {
        for (PrefabRotation turn : PrefabRotation.VALUES) {
            Yard yard = new Yard((x, z) -> 64);
            Blueprint plan = cabin().turned(turn).placed(PrefabRotation.ROTATION_0, new Vector3i(3, 63, 3));
            yard.me = new Step(0, 64, 0);
            yard.stock(plan);
            Foreman foreman = yard.build(plan, LIMIT);
            verify(yard, plan, foreman);
            assertFalse(foreman.flawed());
            System.out.println("cabin " + turn + " " + yard.jobs + " jobs for " + plan.pieces().size());
        }
    }

    @Test
    void cabinStandsOnASlope() {
        for (IntBinaryOperator relief : List.<IntBinaryOperator>of((x, z) -> 64 + Math.floorDiv(x, 4),
            (x, z) -> 64 + Math.floorMod(x * 7 + z * 3, 3) / 2, (x, z) -> 64 + Math.floorDiv(x + z, 5))) {
            Yard yard = new Yard(relief);
            Blueprint plan = settle(yard, cabin());
            yard.stock(plan);
            verify(yard, plan, yard.build(plan, LIMIT));
        }
    }

    @Test
    void anInterruptedSiteIsFinishedByANewForeman() {
        for (int pause = 5; pause < 260; pause += 31) {
            Yard yard = new Yard((x, z) -> 64);
            Blueprint plan = settle(yard, cabin());
            yard.stock(plan);
            yard.build(plan, pause);
            verify(yard, plan, yard.build(plan, LIMIT));
        }
    }

    @Test
    void aDamagedHouseIsRepaired() {
        Yard yard = new Yard((x, z) -> 64);
        Blueprint plan = settle(yard, cabin());
        yard.stock(plan);
        yard.build(plan, LIMIT);
        for (int index = 0; index < plan.pieces().size(); index += 9) {
            Piece piece = plan.pieces().get(index);
            if (piece.cell().y < 64) {
                continue;
            }
            yard.blocks.put(piece.cell(), AIR);
            piece.covers().forEach(cover -> yard.blocks.put(cover, AIR));
            yard.bag.merge(piece.item(), 1, Integer::sum);
        }
        verify(yard, plan, yard.build(plan, LIMIT));
    }

    @Test
    void missingMaterialsStopTheWorkInsteadOfSkippingWalls() {
        Yard yard = new Yard((x, z) -> 64);
        Blueprint plan = settle(yard, cabin());
        yard.stock(plan);
        yard.bag.put(STONE, 60);
        Foreman foreman = new Foreman(yard, yard, plan, yard.props, false);
        Foreman.Job job = foreman.next(yard.me);
        while (job.kind() != Foreman.Kind.LACK) {
            yard.perform(foreman, job);
            job = foreman.next(yard.me);
        }
        assertEquals(0, yard.bag.get(STONE));
        yard.bag.put(STONE, 200);
        verify(yard, plan, yard.build(plan, LIMIT));
    }

    @Test
    void anUnobtainableItemIsLeftOut() {
        Yard yard = new Yard((x, z) -> 64);
        Blueprint plan = settle(yard, cabin());
        yard.stock(plan);
        yard.bag.remove("Furniture_Crude_Window");
        Foreman foreman = new Foreman(yard, yard, plan, yard.props, false);
        foreman.omit("Furniture_Crude_Window");
        for (Foreman.Job job = foreman.next(yard.me); job.kind() != Foreman.Kind.DONE; job = foreman.next(yard.me)) {
            yard.perform(foreman, job);
        }
        assertTrue(foreman.flawed());
        assertEquals(List.of(), foreman.remaining());
    }

    @Test
    void gamePrefabsAreBuilt() throws IOException {
        Assumptions.assumeTrue(Files.exists(ASSETS));
        Palette palette = new Palette(STONE, "Wood_Softwood_Planks", "Wood_Beech_Trunk", "Furniture_Crude_Door",
            "Furniture_Crude_Window", item -> !item.contains("Deco") && !item.startsWith("Plant_"));
        List<String> problems = new ArrayList<>();
        try (ZipFile assets = new ZipFile(ASSETS.toFile())) {
            for (String name : List.of(
                "Server/Prefabs/Monuments/Incidental/Softwood/Cottage/Incidental_Softwood_001.prefab.json",
                "Server/Prefabs/Monuments/Incidental/Quartzite/Cottage/Incidental_Quartzite_001.prefab.json",
                "Server/Prefabs/Monuments/Incidental/Grasslands/Hunting/Cabins/"
                    + "Incidental_Grasslands_Cabins_Incidentals_Grasslands_Hunting_Cabins_002.prefab.json")) {
                Blueprint model = Prefab.read(name, new InputStreamReader(
                    assets.getInputStream(assets.getEntry(name)), StandardCharsets.UTF_8), palette::substitute);
                Yard yard = new Yard((x, z) -> 64);
                Blueprint plan = settle(yard, model);
                yard.stock(plan);
                yard.bag.merge(DIRT, 200, Integer::sum);
                long start = System.nanoTime();
                Foreman foreman = yard.build(plan, LIMIT);
                System.out.printf("%s pieces %d jobs %d left %d props %d %.1f ms/job%n", name, plan.pieces().size(),
                    yard.jobs, foreman.remaining().size(), yard.props.size(),
                    (System.nanoTime() - start) * 1e-6 / yard.jobs);
                System.out.println(foreman.remaining().stream().limit(12).toList());
                if (!foreman.remaining().isEmpty() || !yard.props.isEmpty() || !yard.escapes(plan)) {
                    problems.add(name);
                }
            }
        }
        assertEquals(List.of(), problems);
    }
}
