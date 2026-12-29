package fr.catanna.autoplay.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Survey;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ItineraryTest {
    private static final Survey.Site FOREST = new Survey.Site("Forest", "Forest_Birch", Set.of("Copper", "Iron"), false);
    private static final Survey.Site DESERT = new Survey.Site("Desert", "Dunes", Set.of("Copper", "Thorium"), false);
    private static final Survey.Site SEA = new Survey.Site("Ocean", "Deep", Set.of("Copper", "Thorium"), true);

    private static Itinerary searched(Survey survey, String vein) {
        Itinerary itinerary = new Itinerary(survey, vein, 0, 0);
        assertTrue(itinerary.search(Integer.MAX_VALUE));
        return itinerary;
    }

    @Test
    void walksWellInsideTheNearestSuitableZone() {
        Itinerary.Waypoint end = searched((x, z) -> x > 1000 ? DESERT : FOREST, "Thorium").route().getLast();
        assertTrue(end.x() > 1064 && end.x() < 1200);
    }

    @Test
    void findsTheForestWhereATreeGrows() {
        Survey.Site azure = new Survey.Site("Forest", "Forest_Azure", Set.of("Copper"), false);
        Itinerary.Waypoint end = searched((x, z) -> z < -500 ? azure : FOREST, "Azure").route().getLast();
        assertTrue(end.z() < -564 && end.z() > -700);
    }

    @Test
    void goesAroundTheSeaWhenTheDetourIsWorthIt() {
        Survey survey = (x, z) -> x > 1000 ? DESERT : x > 400 && z < 300 ? SEA : FOREST;
        assertTrue(searched(survey, "Thorium").route().stream()
            .noneMatch(waypoint -> survey.at(waypoint.x(), waypoint.z()).sea()));
    }

    @Test
    void crossesTheSeaWhenNothingElseLeadsThere() {
        Survey survey = (x, z) -> x > 1000 ? DESERT : x > 400 ? SEA : FOREST;
        assertFalse(searched(survey, "Thorium").route().isEmpty());
    }

    @Test
    void admitsThatAVeinDoesNotExist() {
        assertEquals(0, searched((x, z) -> FOREST, "Mithril").route().size());
    }

    @Test
    void spreadsTheSearchOverSeveralTicks() {
        Itinerary itinerary = new Itinerary((x, z) -> x > 1000 ? DESERT : FOREST, "Thorium", 0, 0);
        assertFalse(itinerary.search(10));
        assertTrue(itinerary.route().isEmpty());
        assertTrue(itinerary.search(100_000));
    }

    @Test
    void leadsToAKnownPlace() {
        Itinerary itinerary = new Itinerary((x, z) -> FOREST, new Itinerary.Waypoint(900, -700), 0, 0);
        assertTrue(itinerary.search(Integer.MAX_VALUE));
        Itinerary.Waypoint end = itinerary.route().getLast();
        assertTrue(Math.abs(end.x() - 900) <= 64 && Math.abs(end.z() + 700) <= 64);
    }

    private static Survey.Site home(int rank, String... game) {
        return new Survey.Site("Zone" + rank + "_Tier1", "Plains", Set.of("Copper"), false, Set.of(game));
    }

    @Test
    void walksToWhereTheGameLives() {
        Survey survey = (x, z) -> x > 700 ? home(1, "Spider", "Rat") : home(1, "Rabbit");
        Itinerary hunt = new Itinerary(survey, site -> site.hosts(Set.of("Spider")), 1, 1, 0, 0);
        assertTrue(hunt.search(Integer.MAX_VALUE));
        assertTrue(hunt.route().getLast().x() > 764);
    }

    @Test
    void leavesTheHarderZoneForLater() {
        Survey survey = (x, z) -> x > 500 ? home(4, "Bear") : x < -1500 ? home(2, "Bear") : home(1, "Rabbit");
        Itinerary modest = new Itinerary(survey, site -> site.hosts(Set.of("Bear")), 2, 2, 0, 0);
        assertTrue(modest.search(Integer.MAX_VALUE));
        assertTrue(modest.route().getLast().x() < -1500);
        Itinerary bold = new Itinerary(survey, site -> site.hosts(Set.of("Bear")), 4, 4, 0, 0);
        assertTrue(bold.search(Integer.MAX_VALUE));
        assertTrue(bold.route().getLast().x() > 500);
    }

    @Test
    void readsTheRankOfAZone() {
        assertEquals(3, home(3).rank());
        assertEquals(0, FOREST.rank());
    }

    @Test
    void findsASmallVillageByTheNameOfItsClan() {
        Survey.Site village =
            new Survey.Site("Zone3_Tier3", "Custom_Village_Outlander_Tier3", Set.of("Cobalt"), false);
        Survey survey = (x, z) -> x >= 640 && x < 704 && z >= 0 && z < 64 ? village : home(3, "Rabbit");
        Itinerary raid = new Itinerary(survey, site -> site.hosts(Set.of("Outlander_Peon")), 3, 3, 0, 0);
        assertTrue(raid.search(Integer.MAX_VALUE));
        assertEquals(new Itinerary.Waypoint(672, 32), raid.route().getLast());
        assertFalse(village.hosts(Set.of("Goblin_Miner")));
    }

    @Test
    void avoidsLandItKnowsToBeHard() {
        Survey survey = new Survey() {
            @Override
            public Site at(int x, int z) {
                return x > 1000 ? DESERT : FOREST;
            }

            @Override
            public double hardship(int x, int z) {
                return x > 300 && x < 700 && Math.abs(z) < 200 ? 30 : 1;
            }
        };
        assertTrue(searched(survey, "Thorium").route().stream().noneMatch(waypoint -> waypoint.x() > 300
            && waypoint.x() < 700 && Math.abs(waypoint.z()) < 200));
    }
}
