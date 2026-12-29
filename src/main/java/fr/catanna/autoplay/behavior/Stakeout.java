package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Duel;
import fr.catanna.autoplay.combat.Fauna;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3dc;

final class Stakeout {
    private static final double SIGHT = 64;
    private static final float GLANCE_SECONDS = 0.5f;
    private static final float APPROACH_SECONDS = 30;

    private final Kit kit;
    private final Fauna fauna;
    private final Duel duel;
    private List<Foe> seen = List.of();
    private Foe target;
    private boolean posted;
    private float untilGlance;
    private float approach;

    Stakeout(Kit kit, Fauna fauna) {
        this.kit = kit;
        this.fauna = fauna;
        duel = new Duel(kit.legs(), kit.threats(), kit.weapons());
    }

    boolean posted() {
        return posted;
    }

    void reset() {
        target = null;
        posted = false;
        untilGlance = 0;
        duel.reset();
    }

    boolean act(float delta, Self self, String clan) {
        untilGlance -= delta;
        if (untilGlance <= 0) {
            untilGlance = GLANCE_SECONDS;
            look(self, clan);
        }
        return target != null && strike(delta, self);
    }

    private void look(Self self, String clan) {
        seen = fauna.spot(self, kit.shared().almanac().join().spoils(), SIGHT).stream()
            .filter(foe -> foe.name().contains(clan) && Lookout.notices(kit, self, foe.position())).toList();
        Foe next = Ambush.pick(seen);
        if (next == null) {
            target = null;
            return;
        }
        if (target == null || !target.ref().equals(next.ref()) && !posted) {
            approach = 0;
            kit.legs().stop();
            kit.voice().say(self, "Repere " + Names.pretty(next.name()) + ", cherche un angle de tir");
            kit.voice().note("Autoplay raid sees %d, picks %s at %.0f m".formatted(
                seen.size(), next.name(), next.distance()));
            target = next;
            return;
        }
        for (Foe foe : seen) {
            target = foe.ref().equals(target.ref()) ? foe : target;
        }
    }

    private boolean strike(float delta, Self self) {
        if (!fauna.alive(self, target)) {
            reset();
            return true;
        }
        Vector3dc place = kit.threats().locate(self, target);
        double distance = place.distance(self.position());
        kit.marker().entity(self, target.ref(), true);
        approach += delta;
        if (!kit.weapons().shoots(self) || approach > APPROACH_SECONDS) {
            posted = false;
            duel.fight(delta, self, List.of(target));
            return true;
        }
        Vector3dc own = self.position();
        posted = Ambush.suits(kit.legs().terrain(), own.x(), own.y(), own.z(), target, seen);
        if (posted) {
            kit.legs().stop();
            kit.legs().face(self, place.x(), place.y() + 1, place.z());
            kit.weapons().shoot(delta, self, kit.legs().terrain(), target, distance, false);
            kit.legs().rest(self);
            return true;
        }
        if (kit.legs().arrived() && self.settled()) {
            Foe quarry = target;
            List<Foe> crowd = seen;
            if (distance > SIGHT / 2 || !kit.legs().reach(own, step ->
                Ambush.suits(kit.legs().terrain(), step, quarry, crowd))) {
                kit.legs().head(own, (int) Math.floor(place.x()), (int) Math.floor(place.y()),
                    (int) Math.floor(place.z()));
            }
        }
        kit.legs().go(delta, self);
        return true;
    }
}
