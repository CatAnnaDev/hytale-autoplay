package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class Prowl {
    private static final double SEARCHED = 12;
    private static final double SEARCHED_ROOM = 6;

    private final Kit kit;
    private final List<Beat> beats = new ArrayList<>();
    private Beat beat;

    Prowl(Kit kit) {
        this.kit = kit;
    }

    void open(List<Beat> places) {
        beats.clear();
        beats.addAll(places);
        beat = null;
    }

    void pause() {
        beat = null;
    }

    boolean searched() {
        return beats.isEmpty();
    }

    boolean sweep(float delta, Self self) {
        beats.removeIf(place -> place.away(self) < (place.y() == Beat.SURFACE ? SEARCHED : SEARCHED_ROOM));
        if (beats.isEmpty()) {
            return false;
        }
        if (beat == null || !beats.contains(beat)) {
            beat = beats.stream().min(Comparator.comparingDouble(place -> place.away(self))).get();
            kit.voice().say(self, "Fouille le camp, reste " + beats.size() + " coins");
            kit.weapons().ready(self);
            if (beat.y() == Beat.SURFACE) {
                kit.legs().head(self.position(), beat.x(), beat.z());
            } else {
                kit.legs().head(self.position(), beat.x(), beat.y(), beat.z());
            }
        }
        if (kit.legs().go(delta, self) != Navigation.Progress.MOVING && self.settled()) {
            beats.remove(beat);
            beat = null;
        }
        return true;
    }
}
