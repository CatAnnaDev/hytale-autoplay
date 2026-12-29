package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Estate;
import fr.catanna.autoplay.items.Toolkit;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Removal {
    private static final float LIMIT_SECONDS = 45;
    private static final double NEIGHBOURHOOD = 48;
    private static final int ROOM = 5;

    private final Kit kit;
    private final Chests chests;
    private final Errand errand;
    private Vector3i place;
    private boolean arrived;
    private float spent;

    Removal(Kit kit, Chests chests) {
        this.kit = kit;
        this.chests = chests;
        errand = new Errand(kit);
    }

    boolean busy() {
        return place != null;
    }

    void interrupt() {
        place = null;
    }

    boolean begin(Self self, Vector3i target) {
        if (Chests.ITEM.equals(label(target)) && Cargo.free(self) < ROOM || !errand.begin(self, target)) {
            return false;
        }
        place = target;
        arrived = false;
        spent = 0;
        kit.voice().say(self, "Reprend " + Names.pretty(label(target)));
        return true;
    }

    boolean stands(Vector3i target) {
        return Toolkit.burdens(kit.blocks().getBlock(target.x, target.y, target.z));
    }

    Vector3i surplus(Self self) {
        Chronicle records = kit.records();
        Blueprint.Box box = records.deed().box();
        for (String kind : records.kinds()) {
            List<Vector3i> places = records.places(kind);
            if (kind.equals(Chests.ITEM) || places.stream().noneMatch(site -> box.contains(site.x, site.y, site.z, 0))) {
                continue;
            }
            int best = places.stream().filter(site -> box.contains(site.x, site.y, site.z, 0))
                .mapToInt(records::tier).max().orElse(1);
            for (Vector3i site : places) {
                if (records.tier(site) <= best && !box.contains(site.x, site.y, site.z, 0) && records.based(site) && stands(site)
                    && self.position().distance(site.x, site.y, site.z) <= NEIGHBOURHOOD) {
                    return site;
                }
            }
        }
        return null;
    }

    boolean advance(float delta, Self self) {
        if (!arrived) {
            Navigation.Progress progress = errand.advance(delta, self);
            if (progress == Navigation.Progress.MOVING) {
                return true;
            }
            arrived = progress == Navigation.Progress.ARRIVED;
            return !arrived ? quit("cannot reach") : !stands(place) || Estate.mine(self, place) || quit("did not place");
        }
        spent += delta;
        if (!stands(place)) {
            kit.voice().note("Autoplay moved out %d %d %d".formatted(place.x, place.y, place.z));
            Vector3i gone = place;
            List.copyOf(kit.records().kinds()).stream().filter(Chronicle::settlement)
                .forEach(kind -> kit.records().prune(kind, gone::equals));
            place = null;
            return false;
        }
        kit.stations().collect(self, place);
        boolean empty = Cargo.unload(self, place);
        chests.save(self, place);
        if (!empty) {
            chests.shun(place);
            return quit("has no room to empty");
        }
        if (spent > LIMIT_SECONDS) {
            return quit("cannot break");
        }
        kit.legs().rest(self);
        kit.hands().gather(delta, self, place);
        return true;
    }

    private boolean quit(String reason) {
        kit.voice().note("Autoplay %s %d %d %d".formatted(reason, place.x, place.y, place.z));
        place = null;
        return false;
    }

    private String label(Vector3i target) {
        return new WorldSite(kit).label(target);
    }
}
