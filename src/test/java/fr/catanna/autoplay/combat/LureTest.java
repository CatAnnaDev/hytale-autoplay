package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class LureTest {
    private static final Terrain WALL = (x, y, z) -> y < 64 || x == 5 && y < 70 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private static final Foe MAGE = new Foe(null, "Mage", new Vector3d(12.5, 64, 0.5), 12, 60, 60,
        Bite.of(new Shot(25, 1.8, 1, 20, 0)), true, 5);
    private static final Foe SOLDIER = new Foe(null, "Soldier", new Vector3d(3.5, 64, 0.5), 3, 60, 60,
        new Bite(20, 1.8), true, 8);

    @Test
    void behindAWallOnlyTheSwordsmanCounts() {
        assertEquals(List.of(SOLDIER), Haven.lured(WALL, new Vector3d(0.5, 64, 0.5), List.of(MAGE, SOLDIER)));
    }

    @Test
    void inTheOpenBothCount() {
        assertEquals(List.of(MAGE, SOLDIER), Haven.lured(WALL, new Vector3d(8.5, 64, 0.5), List.of(MAGE, SOLDIER)));
    }
}
