package fr.catanna.autoplay.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hypixel.hytale.component.Ref;
import fr.catanna.autoplay.world.Terrain;
import java.util.List;
import org.joml.Vector2d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class MeleeTest {
    private static final Bite AXE = new Bite(18, 1.5, 0.37, 2.5);
    private static final Bite ORB = Bite.of(new Shot(17, 2, 1, 30, 0));
    private static final Terrain FLAT = (x, y, z) -> y < 64 ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;
    private static final Terrain WALLED = (x, y, z) -> y < 64 || x == 3 && y < 67 && Math.abs(z) < 3
        ? Terrain.Cell.SOLID : Terrain.Cell.OPEN;

    private static Foe foe(double distance, float health, Bite bite) {
        return new Foe(new Ref<>(null), "test", new Vector3d(distance, 64, 0.5), distance, health, health, bite, true);
    }

    @Test
    void hitsTheOneOnItsBackBeforeAnyDistantShooter() {
        Foe berserker = foe(2, 103, AXE);
        Foe mage = foe(12, 10, Bite.of(new Shot(60, 1, 1, 30, 0)));
        assertSame(berserker, Triage.choose(List.of(mage, berserker), mage, 53));
        assertSame(mage, Triage.choose(List.of(mage, foe(9, 103, AXE)), mage, 53));
    }

    @Test
    void keepsItsBreathForTheBlowsThatMatter() {
        assertFalse(Thrift.answers(4, 160, 160, 10, true, false));
        assertFalse(Thrift.answers(18, 160, 160, 3, true, false));
        assertFalse(Thrift.answers(18, 160, 160, 9, true, false));
        assertTrue(Thrift.answers(29, 160, 160, 6, true, false));
        assertFalse(Thrift.answers(18, 60, 160, 2, true, false));
        assertTrue(Thrift.answers(18, 28, 160, 2, true, false));
        assertTrue(Thrift.answers(4, 160, 160, 2, false, false));
        assertFalse(Thrift.answers(11, 161, 160, 10, false, true));
        assertTrue(Thrift.answers(17, 161, 160, 10, false, true));
    }

    @Test
    void slipsAwayFromTheRealPathOfTheShot() {
        Vector3d own = new Vector3d(0.5, 64, 0.5);
        Dart aimed = new Dart(new Vector3d(12.5, 65, 0.3), new Vector3d(-30, 0, 0), 0.2);
        assertTrue(aimed.threatens(own));
        assertEquals(0.4, aimed.arrival(own), 1e-9);
        assertEquals(0.2, Math.abs(aimed.aside(own)), 1e-9);
        Vector2d away = aimed.away(aimed.aside(own) > 0 ? 1 : -1);
        Vector3d moved = new Vector3d(own).add(away.x, 0, away.y);
        assertTrue(Math.abs(aimed.aside(moved)) > 1);
        assertFalse(aimed.threatens(moved));
        assertFalse(aimed.unavoidable(own, Weave.STRIDE));
        assertTrue(new Dart(new Vector3d(4, 65, 0.5), new Vector3d(-30, 0, 0), 0.2).unavoidable(own, Weave.STRIDE));
        assertFalse(new Dart(new Vector3d(-4, 65, 0.5), new Vector3d(-30, 0, 0), 0.2).threatens(own));
    }

    @Test
    void keepsClosingInWhileItSlipsAside() {
        Vector3d own = new Vector3d(0.5, 64, 0.5);
        Vector2d way = Weave.closing(FLAT, own, new Vector3d(12.5, 64, 0.5), new Vector2d(0, 1));
        assertTrue(way.x > 0.5 && way.y > 0.7);
        assertEquals(1, way.length(), 1e-9);
    }

    @Test
    void readsTheSpeedOfAShotFromWhereItWas() {
        Dart first = new Dart(new Vector3d(10, 65, 0), new Vector3d(), 0);
        Dart second = Flak.advance(first, new Vector3d(9, 65, 0), 0.05f);
        assertEquals(-20, second.velocity().x(), 1e-6);
        assertEquals(second.velocity(), Flak.advance(second, new Vector3d(9, 65, 0), 0.05f).velocity());
    }

    @Test
    void hidesOnlyWhenSomethingStopsTheShots() {
        Vector3d own = new Vector3d(5.5, 64, 0.5);
        List<org.joml.Vector3dc> shooter = List.of(new Vector3d(15.5, 64, 0.5));
        assertFalse(Haven.offered(FLAT, own, shooter));
        assertFalse(Haven.hidden(WALLED, own, shooter));
        assertTrue(Haven.offered(WALLED, own, shooter));
        assertTrue(Haven.hidden(WALLED, new Vector3d(1.5, 64, 0.5), shooter));
    }

    @Test
    void takesCoverFromShootersOnlyWhileNobodyIsClose() {
        assertTrue(Haven.calm(List.of(foe(12, 61, ORB), foe(9, 103, AXE))));
        assertFalse(Haven.calm(List.of(foe(12, 61, ORB), foe(3, 103, AXE))));
        assertTrue(Haven.calm(List.of(foe(12, 61, ORB))));
        assertFalse(Haven.calm(List.of(foe(9, 103, AXE))));
    }

    @Test
    void countsOnFewerDodgesAgainstACrowd() {
        assertEquals(0.3, Prowess.crowded(0.3, 1), 1e-9);
        assertEquals(0.65, Prowess.crowded(0.3, 2), 1e-9);
        assertTrue(Prowess.crowded(0.3, 4) > Prowess.crowded(0.3, 3));
    }
}
