package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Duel;
import fr.catanna.autoplay.combat.Fauna;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.items.Coffers;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Trial implements Behavior {
    private static final String WAVE = "Coffer_Goblin_";
    private static final double POST = 4;
    private static final double REACH = 40;
    private static final long LIMIT_NANOS = 135_000_000_000L;
    private static final float LOOK_SECONDS = 0.3f;

    private final Kit kit;
    private final Fauna fauna;
    private final Coffers coffers;
    private final Duel duel;
    private Vector3i coffer;
    private List<Foe> wave = List.of();
    private boolean returning;
    private long openedAt;
    private float untilLook;

    Trial(Kit kit, Fauna fauna) {
        this.kit = kit;
        this.fauna = fauna;
        coffers = new Coffers(kit.legs().terrain(), kit.blocks());
        duel = new Duel(kit.legs(), kit.threats(), kit.weapons());
    }

    void begin(Vector3i place) {
        coffer = place;
        openedAt = System.nanoTime();
        interrupt();
    }

    @Override
    public boolean act(float delta, Self self) {
        if (coffer == null) {
            return false;
        }
        if (System.nanoTime() - openedAt > LIMIT_NANOS || coffers.state(coffer) == Coffers.State.GONE) {
            conclude(self);
            return false;
        }
        untilLook -= delta;
        if (untilLook <= 0) {
            untilLook = LOOK_SECONDS;
            wave = fauna.spot(self, kit.shared().almanac().join().spoils(), REACH).stream()
                .filter(foe -> foe.name().startsWith(WAVE)).toList();
        }
        List<Foe> left = wave.stream().filter(foe -> fauna.alive(self, foe)).toList();
        if (left.isEmpty()) {
            hold(delta, self);
        } else {
            returning = false;
            duel.fight(delta, self, left);
            if (duel.rival() != null) {
                kit.marker().entity(self, duel.rival().ref(), true);
            }
        }
        return true;
    }

    @Override
    public void interrupt() {
        wave = List.of();
        untilLook = 0;
        returning = false;
        duel.reset();
    }

    @Override
    public void mourn() {
        coffer = null;
    }

    private void conclude(Self self) {
        kit.voice().say(self, "Epreuve terminee, prend le butin");
        kit.voice().note("Autoplay held its coffer for %.0f s".formatted((System.nanoTime() - openedAt) / 1e9));
        coffer = null;
        interrupt();
        kit.legs().stop();
    }

    private void hold(float delta, Self self) {
        kit.marker().block(self, coffer);
        if (self.position().distance(coffer.x + 0.5, coffer.y, coffer.z + 0.5) <= POST) {
            returning = false;
            kit.legs().stop();
            kit.legs().rest(self);
            return;
        }
        returning = returning || kit.legs().head(self.position(), coffer.x, coffer.y, coffer.z);
        if (kit.legs().go(delta, self) != Navigation.Progress.MOVING && self.settled()) {
            returning = false;
        }
    }
}
