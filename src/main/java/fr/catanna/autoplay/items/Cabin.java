package fr.catanna.autoplay.items;

import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.joml.Vector3i;

public final class Cabin {
    public record Materials(String stone, String planks, String roof, String door, String window, String bed) {}

    private static final int ACROSS = 1;
    private static final String[] FLOOR = {
        "#######", "#######", "#######", "#######", "#######", "#######", "#######"};
    private static final String[] GROUND = {
        "P#####P", "#T-B-U#", "#.....#", "#C...Z#", "#....-#", "#C..T.#", "P##D##P"};
    private static final String[] MIDDLE = {
        "P#####P", "#...--#", "#.....#", "W.....W", "#.....#", "#.....#", "P##-##P"};
    private static final String[] UPPER = {
        "P#####P", "#.....#", "#.....#", "#.....#", "#.....#", "#.....#", "P#####P"};
    private static final String[] ROOF = {
        "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR"};
    private static final String[][] LAYERS = {FLOOR, GROUND, MIDDLE, UPPER, ROOF};

    private Cabin() {}

    public static Blueprint design(Materials materials) {
        List<Piece> pieces = new ArrayList<>();
        Set<Vector3i> hollow = new HashSet<>();
        List<Vector3i> berth = new ArrayList<>();
        for (int y = 0; y < LAYERS.length; y++) {
            for (int z = 0; z < LAYERS[y].length; z++) {
                for (int x = 0; x < LAYERS[y][z].length(); x++) {
                    Vector3i cell = new Vector3i(x, y, z);
                    switch (LAYERS[y][z].charAt(x)) {
                        case '#' -> pieces.add(new Piece(cell, materials.stone, 0, List.of()));
                        case 'P' -> pieces.add(new Piece(cell, materials.planks, 0, List.of()));
                        case 'R' -> pieces.add(new Piece(cell, materials.roof, 0, List.of()));
                        case 'W' -> pieces.add(new Piece(cell, materials.window, ACROSS, List.of()));
                        case 'D' -> pieces.add(new Piece(cell, materials.door, 0, List.of(beside(cell, 0, 1))));
                        case 'T' -> pieces.add(new Piece(cell, "Furniture_Crude_Torch", 0, List.of()));
                        case 'C' -> pieces.add(new Piece(cell, Chests.ITEM, ACROSS, List.of()));
                        case 'B' -> pieces.add(new Piece(cell, "Bench_WorkBench", 0, List.of(beside(cell, -1, 0))));
                        case 'U' -> pieces.add(new Piece(cell, "Bench_Furnace", 0,
                            List.of(beside(cell, -1, 0), beside(cell, 0, 1), beside(cell, -1, 1))));
                        case 'Z' -> {
                            Vector3i foot = new Vector3i(x, y, z + 1);
                            berth.addAll(List.of(cell, foot));
                            if (materials.bed == null) {
                                hollow.addAll(berth);
                            } else {
                                pieces.add(new Piece(cell, materials.bed, 0, List.of(foot)));
                            }
                        }
                        case '.' -> hollow.add(cell);
                        default -> {}
                    }
                }
            }
        }
        return new Blueprint("cabane", List.copyOf(pieces), hollow, berth);
    }

    private static Vector3i beside(Vector3i cell, int dx, int dy) {
        return new Vector3i(cell.x + dx, cell.y + dy, cell.z);
    }
}
