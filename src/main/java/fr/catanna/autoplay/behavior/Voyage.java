package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Readiness;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.motion.Navigation;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Survey;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Voyage implements Behavior {
    private static final double ROLLING = 240;
    private static final double DETOUR = 40;
    private static final double USEFUL_LEG = 8;
    private static final int MAX_FAILURES = 6;
    private static final long PAUSE_NANOS = 120_000_000_000L;
    private static final long DWELL_NANOS = 240_000_000_000L;
    private static final long PLEDGE_NANOS = 1_200_000_000_000L;
    private static final double ASTRAY = 400;

    private final Kit kit;
    private final Forage forage;
    private final Ground ground = new Ground();
    private final Ferry ferry;
    private final Set<String> barren = new HashSet<>();
    private String vein;
    private Quest quest;
    private long settledAt = System.nanoTime();
    private long arrivedAt = settledAt - DWELL_NANOS;
    private long pledgedAt;
    private int readiness;
    private boolean ordered;
    private boolean underway;
    private Inquiry inquiry;
    private List<Itinerary.Waypoint> route = List.of();
    private int cursor;
    private double legStart;
    private int failures;
    private long pausedAt = System.nanoTime() - PAUSE_NANOS;

    Voyage(Kit kit, Forage forage) {
        this.kit = kit;
        this.forage = forage;
        ferry = new Ferry(kit);
    }

    Ferry ferry() {
        return ferry;
    }

    Ground ground() {
        return ground;
    }

    boolean needed(Self self, Quest quest) {
        long now = System.nanoTime();
        if (quest == null || now - pausedAt < PAUSE_NANOS || now - (quest.game() ? settledAt : arrivedAt) < DWELL_NANOS
            || barren.contains(quest.name())) {
            return false;
        }
        Survey.Site here = kit.survey().at(floor(self.position().x()), floor(self.position().z()));
        return !here.veins().isEmpty() && !quest.wanted().test(here);
    }

    void begin(Self self, Quest sought) {
        Survey.Site here = kit.survey().at(floor(self.position().x()), floor(self.position().z()));
        kit.voice().note("Autoplay leaves %s for %s, its game was %s".formatted(
            here.biome(), sought.name(), here.game()));
        kit.legs().stop();
        start(self, Inquiry.about(kit.shared().behest().inhabited(kit.survey()), sought, Readiness.zone(self), self.position().x(), self.position().z()),
            sought.name());
        quest = sought;
        kit.voice().say(self, (sought.game() ? "Cherche ou vit le gibier a " : "Cherche une zone a ") + sought.name());
    }

    void travel(Self self, Itinerary.Waypoint place, String name) {
        if (ferry.take(self, place.x(), place.z())) {
            return;
        }
        ferry.walk(self, place.x(), place.z());
        start(self, Inquiry.about(kit.survey(), place, self.position().x(), self.position().z()), name);
        kit.legs().head(self.position(), place.x(), place.z());
    }

    boolean active() {
        return inquiry != null || !route.isEmpty();
    }

    boolean resume(Self self) {
        if (!active() || underway) {
            return false;
        }
        if (kit.shared().behest().pending() && !ordered || System.nanoTime() - pledgedAt > PLEDGE_NANOS || Readiness.zone(self) < readiness) {
            drop();
            return false;
        }
        if (inquiry == null) {
            int nearest = cursor;
            for (int index = cursor; index < route.size(); index++) {
                nearest = away(self, index) < away(self, nearest) ? index : nearest;
            }
            if (away(self, nearest) > ASTRAY) {
                drop();
                return false;
            }
            cursor = nearest;
            head(self);
        }
        underway = true;
        kit.voice().say(self, "Reprend la route vers " + vein);
        return true;
    }

    private void drop() {
        underway = false;
        inquiry = null;
        route = List.of();
    }

    private void start(Self self, Inquiry search, String name) {
        pledgedAt = System.nanoTime();
        ordered = kit.shared().behest().pending();
        readiness = Readiness.zone(self);
        underway = true;
        vein = name;
        quest = null;
        inquiry = search;
        route = List.of();
        cursor = 0;
        failures = 0;
    }

    @Override
    public boolean act(float delta, Self self) {
        if (!underway) {
            return false;
        }
        if (inquiry != null) {
            if (inquiry.answered()) {
                depart(self);
            } else {
                kit.legs().go(delta, self);
            }
            return true;
        }
        if (route.isEmpty()) {
            return false;
        }
        if (forage.spot(self, DETOUR)) {
            return true;
        }
        if (away(self, cursor) < ROLLING
            && Itinerary.stretch(route, cursor, self.position().x(), self.position().z()) > cursor) {
            head(self);
        }
        if (kit.legs().go(delta, self) == Navigation.Progress.MOVING || !self.settled()) {
            return true;
        }
        advance(self);
        return !route.isEmpty();
    }

    @Override
    public boolean patient() {
        return underway && inquiry != null;
    }

    @Override
    public void interrupt() {
        underway = false;
    }

    private void depart(Self self) {
        route = inquiry.route();
        kit.voice().note("Autoplay charted the way to %s in %d ms".formatted(vein, inquiry.millis()));
        inquiry = null;
        if (route.isEmpty()) {
            if (quest != null && quest.game()) {
                barren.add(quest.name());
            }
            pausedAt = System.nanoTime();
            kit.voice().say(self, "Aucun chemin trouve vers " + vein);
            return;
        }
        Itinerary.Waypoint end = route.getLast();
        if (ferry.take(self, end.x(), end.z())) {
            drop();
            return;
        }
        kit.voice().say(self, "Voyage vers %s : %d m, zone %s".formatted(
            vein, route.size() * 64, kit.survey().at(end.x(), end.z()).zone()));
        head(self);
    }

    private void advance(Self self) {
        double left = away(self, cursor);
        if (left > Itinerary.NEAR) {
            if (legStart - left > USEFUL_LEG) {
                failures = 0;
            } else if (++failures > MAX_FAILURES) {
                pausedAt = System.nanoTime();
                kit.voice().say(self, "Chemin coupe vers " + vein);
                drop();
                kit.legs().stop();
                return;
            } else {
                kit.legs().avoidHeading();
                cursor = Math.min(cursor + 1, route.size() - 1);
            }
        } else if (cursor == route.size() - 1) {
            kit.voice().say(self, "Arrive : " + vein);
            if (quest != null) {
                arrivedAt = settledAt = System.nanoTime();
                if (quest.game()) {
                    ground.arrive(route.getLast().x(), route.getLast().z(), settledAt);
                }
            }
            drop();
            kit.legs().stop();
            return;
        }
        head(self);
    }

    private void head(Self self) {
        cursor = Itinerary.stretch(route, cursor, self.position().x(), self.position().z());
        legStart = away(self, cursor);
        kit.weapons().ready(self);
        kit.legs().head(self.position(), route.get(cursor).x(), route.get(cursor).z());
    }

    private double away(Self self, int waypoint) {
        return Math.hypot(route.get(waypoint).x() - self.position().x(), route.get(waypoint).z() - self.position().z());
    }

    private static int floor(double value) {
        return (int) Math.floor(value);
    }
}
