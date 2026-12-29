package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class AmbushTest {
    private static final Terrain PLAIN = (x, y, z) -> y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    private static Foe at(String name, double x, double z) {
        return new Foe(null, name, new Vector3d(x, 64, z), Math.hypot(x, z), 61, 61, null, false);
    }

    @Test
    void picksTheOneStandingAlone() {
        Foe alone = at("Outlander_Hunter", 30, 0);
        assertEquals(alone, Ambush.pick(List.of(at("Outlander_Priest", 0, 22), at("Outlander_Berserker", 2, 22), alone)));
    }

    @Test
    void shootsFromBeyondTheirSight() {
        Foe target = at("Outlander_Priest", 0, 0);
        List<Foe> lone = List.of(target);
        assertTrue(Ambush.suits(PLAIN, 20, 64, 0, target, lone));
        assertFalse(Ambush.suits(PLAIN, 12, 64, 0, target, lone));
        assertFalse(Ambush.suits(PLAIN, 30, 64, 0, target, lone));
        assertFalse(Ambush.suits(PLAIN, 20, 64, 0, target, List.of(target, at("Outlander_Berserker", 28, 0))));
    }
}
