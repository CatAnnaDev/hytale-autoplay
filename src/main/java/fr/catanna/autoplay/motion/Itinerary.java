package fr.catanna.autoplay.motion;

import fr.catanna.autoplay.world.Survey;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.Predicate;

public final class Itinerary {
    public record Waypoint(int x, int z) {}

    private record Visit(int x, int z, double cost) {}

    public static final double NEAR = 40;
    private static final double STRIDE = 360;
    private static final double SWERVE = 48;
    private static final int CELL = 64;
    private static final int MAX_CELLS = 40_000;
    private static final double SEA_COST = 5;
    private static final double PERIL_COST = 3;
    private static final int FEARLESS = Integer.MAX_VALUE;

    private interface Destination {
        boolean reached(int x, int z);
    }

    private final Survey survey;
    private final Destination destination;
    private final int ready;
    private final PriorityQueue<Visit> open =
        new PriorityQueue<>((left, right) -> Double.compare(left.cost, right.cost));
    private final Long2DoubleOpenHashMap costs = new Long2DoubleOpenHashMap();
    private final Long2LongOpenHashMap origins = new Long2LongOpenHashMap();
    private List<Waypoint> route = List.of();
    private int visited;
    private boolean finished;

    public Itinerary(Survey survey, String vein, double x, double z) {
        this(survey, site -> site.offers(vein), FEARLESS, FEARLESS, x, z);
    }

    public Itinerary(Survey survey, Predicate<Survey.Site> wanted, int ready, int limit, double x, double z) {
        this.survey = survey;
        this.ready = ready;
        destination = (cellX, cellZ) -> bears(site -> site.rank() <= limit && wanted.test(site), cellX, cellZ);
        begin(x, z);
    }

    public Itinerary(Survey survey, Waypoint place, double x, double z) {
        this.survey = survey;
        ready = FEARLESS;
        destination = (cellX, cellZ) -> cellX == cell(place.x) && cellZ == cell(place.z);
        begin(x, z);
    }

    private void begin(double x, double z) {
        costs.defaultReturnValue(Double.POSITIVE_INFINITY);
        Visit start = new Visit(cell(x), cell(z), 0);
        costs.put(key(start.x, start.z), 0);
        origins.put(key(start.x, start.z), key(start.x, start.z));
        open.add(start);
    }

    public boolean search(int budget) {
        for (int step = 0; step < budget && !finished; step++) {
            Visit current = open.poll();
            if (current == null || ++visited > MAX_CELLS) {
                finished = true;
            } else if (current.cost <= costs.get(key(current.x, current.z))) {
                if (destination.reached(current.x, current.z)) {
                    route = trace(current);
                    finished = true;
                } else {
                    expand(current);
                }
            }
        }
        return finished;
    }

    public List<Waypoint> route() {
        return route;
    }

    private void expand(Visit from) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                Visit next = new Visit(from.x + dx, from.z + dz, from.cost
                    + Math.hypot(dx, dz) * toll(from.x + dx, from.z + dz));
                if (next.cost < costs.get(key(next.x, next.z))) {
                    costs.put(key(next.x, next.z), next.cost);
                    origins.put(key(next.x, next.z), key(from.x, from.z));
                    open.add(next);
                }
            }
        }
    }

    public static int stretch(List<Waypoint> route, int cursor, double x, double z) {
        int farthest = cursor;
        while (farthest < route.size() - 1 && (away(route.get(farthest), x, z) <= NEAR
            || away(route.get(farthest + 1), x, z) <= STRIDE && straight(route, cursor, farthest + 1, x, z))) {
            farthest++;
        }
        return farthest;
    }

    private static boolean straight(List<Waypoint> route, int from, int to, double x, double z) {
        Waypoint end = route.get(to);
        double length = Math.max(1, away(end, x, z));
        for (int index = from; index < to; index++) {
            Waypoint place = route.get(index);
            if (Math.abs((place.x - x) * (end.z - z) - (place.z - z) * (end.x - x)) / length > SWERVE) {
                return false;
            }
        }
        return true;
    }

    private static double away(Waypoint place, double x, double z) {
        return Math.hypot(place.x - x, place.z - z);
    }

    private double toll(int x, int z) {
        Survey.Site site = site(x, z);
        double hardship = survey.hardship(center(x), center(z));
        return (hardship == Survey.UNCHARTED ? 1 : hardship) * (site.sea() ? SEA_COST : 1)
            * (site.rank() > ready ? PERIL_COST : 1);
    }

    private boolean bears(Predicate<Survey.Site> wanted, int x, int z) {
        return rich(wanted, x, z) && (site(x, z).village() || rich(wanted, x + 1, z) && rich(wanted, x - 1, z)
            && rich(wanted, x, z + 1) && rich(wanted, x, z - 1));
    }

    private boolean rich(Predicate<Survey.Site> wanted, int x, int z) {
        Survey.Site site = site(x, z);
        return !site.sea() && wanted.test(site);
    }

    private Survey.Site site(int x, int z) {
        return survey.at(center(x), center(z));
    }

    private List<Waypoint> trace(Visit end) {
        List<Waypoint> found = new ArrayList<>();
        long cell = key(end.x, end.z);
        while (origins.get(cell) != cell) {
            found.add(new Waypoint(center((int) (cell >> 32)), center((int) cell)));
            cell = origins.get(cell);
        }
        Collections.reverse(found);
        return found;
    }

    private static int cell(double coordinate) {
        return Math.floorDiv((int) Math.floor(coordinate), CELL);
    }

    private static int center(int cell) {
        return cell * CELL + CELL / 2;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }
}
