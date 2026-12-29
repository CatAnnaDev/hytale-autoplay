package fr.catanna.autoplay.items;

import fr.catanna.autoplay.items.Canvas.Facing;
import fr.catanna.autoplay.world.Blueprint;
import java.util.List;
import org.joml.Vector3i;

public final class Manor {
    public static final List<String> NAMES = List.of("cabane", "maison", "grande maison", "manoir");
    public static final int LAST = NAMES.size();

    private static final int AXIS = 6;
    private static final int EAVES = 5;
    private static final int STOREY = 4;
    private static final int CELLAR = -STOREY;

    private final Canvas canvas;
    private final Roofing roofing;
    private final Timber timber;
    private final String stone;
    private final String planks;
    private final int level;

    private Manor(Timber timber, int level, boolean mirrored) {
        this.timber = timber;
        this.level = level;
        canvas = new Canvas(AXIS, mirrored);
        roofing = new Roofing(canvas, timber);
        stone = timber.basics().stone();
        planks = timber.basics().planks();
    }

    public static Blueprint design(Timber timber, int level, boolean mirrored) {
        return new Manor(timber, level, mirrored).draw();
    }

    public static int level(String name) {
        return Math.max(1, NAMES.indexOf(name) + 1);
    }

    public static List<Vector3i> fields(Blueprint house) {
        return house.pieces().stream().filter(piece -> piece.item().equals(Timber.SOIL)).map(Blueprint.Piece::cell)
            .filter(cell -> surrounded(house, cell)).toList();
    }

    private static boolean surrounded(Blueprint house, Vector3i cell) {
        return house.pieces().stream().filter(piece -> piece.item().equals(Timber.SOIL) && piece.cell().y == cell.y
            && Math.abs(piece.cell().x - cell.x) <= 1 && Math.abs(piece.cell().z - cell.z) <= 1).count() == 9;
    }

    private Blueprint draw() {
        if (level > 1) {
            canvas.air(0, 0, 1, 2, 2, 2);
        }
        if (level > 3) {
            canvas.air(6, 6, 1, 2, 2, 2);
        }
        canvas.trace(Cabin.design(timber.basics()));
        chimney(level > 3 ? 13 : 9);
        if (level > 3) {
            tower();
            storey();
        }
        if (level > 1) {
            wing();
            porch();
        }
        if (level > 2) {
            hall();
            cellar();
        }
        if (level > 1) {
            wingRoof();
        }
        if (level < 4) {
            canvas.lay(timber.basics().window(), Facing.SOUTH, 3, 6, 6);
            canvas.lay(timber.basics().window(), Facing.SOUTH, 3, 6, 0);
            roofing.alongDepth(0, 6, 0, 6, EAVES);
        }
        return canvas.finish(NAMES.get(level - 1));
    }

    private void chimney(int top) {
        canvas.fill(stone, 5, 5, EAVES, top, 1, 1);
        canvas.cube(timber.pot(), 5, top + 1, 1);
    }

    private void wing() {
        window(Facing.EAST, -8, 2, 3);
        window(Facing.SOUTH, -5, 2, 6);
        window(Facing.SOUTH, -3, 2, 6);
        if (level > 2) {
            canvas.air(-2, -2, 1, 2, 0, 0);
        } else {
            window(Facing.SOUTH, -2, 2, 0);
        }
        canvas.bench("Bench_Builders", Facing.SOUTH, -7, 1, 1, true);
        canvas.bench("Bench_Weapon", Facing.SOUTH, -5, 1, 1, true);
        canvas.bench("Bench_Armour", Facing.NORTH, -7, 1, 5, true);
        canvas.bench("Bench_Cooking", Facing.NORTH, -3, 1, 5, true);
        canvas.lay(Timber.CHEST, Facing.EAST, -7, 1, 3);
        canvas.cube(Timber.TORCH, -5, 1, 5);
        canvas.cube(Timber.TORCH, -1, 1, 1);
        room(-8, 0, 0, 6, 0, stone);
    }

    private void wingRoof() {
        canvas.fill(stone, 0, 0, EAVES, EAVES, 0, 6);
        window(Facing.SOUTH, -4, 6, 6);
        int back = level > 2 ? -11 : 0;
        window(Facing.SOUTH, -4, 6, back);
        for (int x = -8; x <= 0; x++) {
            roofing.gable(x, x, 0, 0, EAVES, Math.min(x + 8, -x));
        }
        roofing.alongDepth(-8, 0, back, 6, EAVES);
    }

    private void porch() {
        canvas.fill(planks, 1, 5, 0, 0, 7, 9);
        for (int x = 1; x <= 5; x += 4) {
            canvas.fill(timber.post(), x, x, 1, 2, 9, 9);
            canvas.cube(Timber.TORCH, x, 1, 7);
        }
        canvas.air(1, 5, 1, 2, 7, 8);
        canvas.air(2, 4, 1, 2, 9, 9);
        for (int x = 0; x <= 6; x++) {
            for (int step = 0; step < 3; step++) {
                roofing.shingle(Facing.SOUTH, x, 3 + step, 9 - step);
            }
        }
    }

    private void hall() {
        window(Facing.SOUTH, -6, 2, -11);
        window(Facing.SOUTH, -2, 2, -11);
        window(Facing.EAST, -8, 2, -4);
        window(Facing.EAST, -8, 2, -8);
        canvas.bench("Bench_Tannery", Facing.WEST, -1, 1, -4, true);
        canvas.bench("Bench_Farming", Facing.WEST, -1, 1, -6, true);
        canvas.bench("Bench_Furniture", Facing.WEST, -1, 1, -8, true);
        canvas.bench("Bench_Furnace", Facing.WEST, -1, 1, -10, true);
        for (int z = -9; z <= -3; z += 2) {
            canvas.lay(Timber.CHEST, Facing.EAST, -7, 1, z);
        }
        for (int z = -8; z <= -4; z += 2) {
            canvas.lay(Timber.CHEST, Facing.EAST, -4, 1, z);
        }
        canvas.lay("Bench_Salvage", Facing.SOUTH, -5, 1, -10);
        canvas.cube(Timber.TORCH, -3, 1, -10);
        canvas.cube(Timber.TORCH, -4, 1, -6 + 3);
        stairs(Facing.WEST, -6, CELLAR + 1, -1);
        room(-8, 0, -11, 0, 0, stone);
    }

    private void cellar() {
        for (int z = -9; z <= -5; z += 4) {
            canvas.fill(Timber.SOIL, -7, -5, CELLAR, CELLAR, z - 1, z + 1);
            canvas.fill(Timber.SOIL, -3, -1, CELLAR, CELLAR, z - 1, z + 1);
        }
        for (int z = -9; z <= -5; z += 2) {
            canvas.cube(Timber.TORCH, -4, CELLAR + 1, z);
        }
        canvas.cube(Timber.TORCH, -1, CELLAR + 1, -2);
        room(-8, 0, -11, 0, CELLAR, stone);
    }

    private void tower() {
        canvas.bench("Bench_Alchemy", Facing.NORTH, 8, 1, 3, true);
        canvas.bench("Bench_Arcane", Facing.SOUTH, 8, 1, -1, true);
        canvas.cube(Timber.TORCH, 7, 1, -1);
        stairs(Facing.SOUTH, 11, 1, 2);
        window(Facing.EAST, 12, 2, 1);
        room(6, 12, -2, 4, 0, stone);
        canvas.air(6, 6, EAVES, EAVES + 1, 2, 2);
        canvas.lay(Timber.CHEST, Facing.SOUTH, 7, EAVES, -1);
        canvas.lay(Timber.CHEST, Facing.SOUTH, 9, EAVES, -1);
        canvas.cube(Timber.TORCH, 7, EAVES, 0);
        stairs(Facing.EAST, 10, EAVES, 3);
        openings(EAVES + 1);
        room(6, 12, -2, 4, STOREY, planks);
        for (int x = 7; x <= 11; x += 2) {
            canvas.lay(Timber.CHEST, Facing.SOUTH, x, EAVES + STOREY, -1);
        }
        canvas.cube(Timber.TORCH, 11, EAVES + STOREY, 3);
        openings(EAVES + STOREY + 1);
        window(Facing.EAST, 6, EAVES + STOREY + 1, 1);
        canvas.air(7, 11, 3 * STOREY, 3 * STOREY, -1, 3);
        room(6, 12, -2, 4, 2 * STOREY, planks);
        roofing.spire(6, 12, -2, 4, 3 * STOREY + 1);
    }

    private void openings(int y) {
        window(Facing.EAST, 12, y, 1);
        window(Facing.SOUTH, 9, y, -2);
        window(Facing.SOUTH, 9, y, 4);
    }

    private void storey() {
        window(Facing.SOUTH, 2, EAVES + 1, 6);
        window(Facing.SOUTH, 4, EAVES + 1, 6);
        window(Facing.SOUTH, 3, EAVES + 1, 0);
        canvas.lay(Timber.CHEST, Facing.SOUTH, 1, EAVES, 1);
        canvas.lay(Timber.CHEST, Facing.SOUTH, 3, EAVES, 1);
        canvas.lay(Timber.CHEST, Facing.EAST, 1, EAVES, 3);
        canvas.bench("Bench_Lumbermill", Facing.NORTH, 1, EAVES, 5, false);
        canvas.lay(Timber.CHEST, Facing.NORTH, 4, EAVES, 5);
        canvas.cube(Timber.TORCH, 5, EAVES, 5);
        room(0, 6, 0, 6, STOREY, planks);
        roofing.alongWidth(0, 6, 0, 6, 2 * STOREY + 1);
    }

    private void room(int left, int right, int back, int front, int floor, String wall) {
        canvas.fill(floor > 0 ? planks : stone, left, right, floor, floor, back, front);
        canvas.air(left + 1, right - 1, floor + 1, floor + STOREY - 1, back + 1, front - 1);
        for (int x = left; x <= right; x += right - left) {
            for (int z = back; z <= front; z += front - back) {
                canvas.fill(floor < 0 ? stone : timber.trim(), x, x, floor + 1, floor + STOREY, z, z);
            }
        }
        canvas.fill(wall, left, right, floor + 1, floor + STOREY - 1, back, front);
        if (floor >= 0) {
            canvas.fill(timber.trim(), left, right, floor + STOREY, floor + STOREY, front, front);
            canvas.fill(planks, left, right, floor + STOREY, floor + STOREY, back, front);
        }
    }

    private void stairs(Facing low, int x, int y, int z) {
        int dx = low == Facing.WEST ? 1 : low == Facing.EAST ? -1 : 0;
        int dz = low == Facing.SOUTH ? -1 : 0;
        for (int step = 0; step < STOREY - 1; step++) {
            canvas.lay(timber.stairs(), low, x + step * dx, y + step, z + step * dz);
            canvas.fill(planks, x + step * dx, x + step * dx, y, y + step - 1, z + step * dz, z + step * dz);
            canvas.air(x + step * dx, x + step * dx, y + step + 1, y + STOREY - 1, z + step * dz, z + step * dz);
        }
    }

    private void window(Facing facing, int x, int y, int z) {
        canvas.lay(timber.basics().window(), facing, x, y, z);
    }
}
