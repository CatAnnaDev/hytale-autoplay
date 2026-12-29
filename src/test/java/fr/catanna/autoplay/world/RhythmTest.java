package fr.catanna.autoplay.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class RhythmTest {
    private static final double DUSK = 19.5;
    private static final double DAWN = 4.79;

    @Test
    void measuresTheShareOfTheNightACreatureIsOut() {
        assertEquals(1, Rhythm.share(0, 24, DUSK, DAWN));
        assertEquals(0, Rhythm.share(6, 18, DUSK, DAWN));
        assertEquals(1, Rhythm.share(19, 5, DUSK, DAWN));
        assertEquals(0.5, Rhythm.share(6, 24, DUSK, DAWN), 0.03);
    }

    @Test
    void skeletonsAreAsCommonByNightAndSheepAreNot() {
        Rhythm rhythm = new Rhythm();
        rhythm.learn("Skeleton_Fighter", 1);
        rhythm.learn("Sheep", 0);
        rhythm.learn("Wolf", 0.5);
        assertEquals(1, rhythm.abroad(List.of("Skeleton_Fighter", "Sheep"), List.of("Skeleton_Fighter")));
        assertEquals(0, rhythm.abroad(List.of("Sheep", "Wolf"), List.of("Sheep")));
        assertEquals(0.5, rhythm.abroad(List.of("Sheep", "Wolf"), List.of()));
        assertTrue(rhythm.abroad(List.of("Dungeon_Boss"), List.of()) == 1);
    }
}
