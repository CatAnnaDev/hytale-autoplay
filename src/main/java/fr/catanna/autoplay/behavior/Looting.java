package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Caches;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Looting implements Behavior {
    private static final double SIGHT = 24;
    private static final double NIGHT_SIGHT = 10;
    private static final double DANGER_RANGE = 12;
    private static final float THINK_SECONDS = 1;
    private static final float HANDLE_SECONDS = 0.35f;
    private static final float LIMIT_SECONDS = 30;

    private final Kit kit;
    private final Caches caches;
    private final Errand errand;
    private final Poise poise;
    private final List<String> haul = new ArrayList<>();
    private Vector3i target;
    private boolean opened;
    private float untilThought;
    private float spent;

    Looting(Kit kit) {
        this.kit = kit;
        caches = new Caches(kit.legs().terrain(), kit.records());
        errand = new Errand(kit);
        poise = new Poise(kit, HANDLE_SECONDS);
    }

    @Override
    public boolean act(float delta, Self self) {
        untilThought -= delta;
        if (target == null) {
            if (untilThought > 0 || !self.settled()) {
                return false;
            }
            untilThought = THINK_SECONDS;
            return choose(self);
        }
        if (opened || Poise.reaches(kit, self, target) && self.settled()) {
            search(delta, self);
            return true;
        }
        Navigation.Progress progress = errand.advance(delta, self);
        if (progress != Navigation.Progress.MOVING && progress != Navigation.Progress.ARRIVED) {
            kit.voice().say(self, "Coffre hors d'atteinte");
            abandon();
        }
        return true;
    }

    @Override
    public void interrupt() {
        target = null;
        opened = false;
        haul.clear();
    }

    private boolean choose(Self self) {
        if (Cargo.free(self) == 0) {
            return false;
        }
        double range = Daylight.night(self) && Daylight.outdoors(self, kit.legs().terrain()) ? NIGHT_SIGHT : SIGHT;
        for (Vector3i place : caches.visible(self, range)) {
            if (kit.threats().near(new Vector3d(place), DANGER_RANGE)) {
                continue;
            }
            if (!errand.begin(self, place)) {
                caches.shun(place);
                continue;
            }
            target = place;
            opened = false;
            spent = 0;
            poise.reset();
            kit.voice().say(self, "Coffre repere, va le fouiller");
            return true;
        }
        return false;
    }

    private void search(float delta, Self self) {
        spent += delta;
        if (spent > LIMIT_SECONDS) {
            abandon();
            return;
        }
        kit.legs().stop();
        kit.marker().block(self, target);
        if (!poise.ready(delta, self, target)) {
            return;
        }
        if (!opened) {
            opened = true;
            caches.open(self, target);
            return;
        }
        short slot = caches.richest(self, target);
        if (slot >= 0) {
            haul.add(caches.take(self, target, slot));
            return;
        }
        caches.leave(self, target);
        kit.voice().say(self, haul.isEmpty() ? "Coffre sans interet" : "Coffre fouille, " + haul.size() + " piles");
        kit.voice().note("Autoplay loot at %d %d %d: %s".formatted(target.x, target.y, target.z, haul));
        interrupt();
    }

    private void abandon() {
        caches.shun(target);
        kit.legs().stop();
        interrupt();
    }
}
