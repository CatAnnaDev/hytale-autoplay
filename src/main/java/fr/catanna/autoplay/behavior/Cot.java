package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Bunk;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Cot {
    private static final float TURN_SECONDS = 1.2f;

    private final Kit kit;
    private final Bunk bunk;
    private final Camp camp;
    private final Errand errand;
    private final Poise poise;
    private Vector3i bed;
    private boolean claimed;

    Cot(Kit kit, Bunk bunk, Camp camp) {
        this.kit = kit;
        this.bunk = bunk;
        this.camp = camp;
        errand = new Errand(kit);
        poise = new Poise(kit, TURN_SECONDS);
    }

    boolean begin(Self self, Vector3i place) {
        bed = place;
        claimed = false;
        poise.reset();
        return errand.begin(self, place);
    }

    Navigation.Progress advance(float delta, Self self) {
        Navigation.Progress progress = errand.advance(delta, self);
        if (progress != Navigation.Progress.ARRIVED || !poise.ready(delta, self, bed)) {
            return progress == Navigation.Progress.ARRIVED ? Navigation.Progress.MOVING : progress;
        }
        if (bunk.owned(self, bed)) {
            if (!bunk.lie(self, bed)) {
                return Navigation.Progress.STUCK;
            }
            camp.adopt(bed);
            return Navigation.Progress.ARRIVED;
        }
        if (claimed) {
            return Navigation.Progress.STUCK;
        }
        claimed = true;
        bunk.claim(self, bed);
        return Navigation.Progress.MOVING;
    }
}
