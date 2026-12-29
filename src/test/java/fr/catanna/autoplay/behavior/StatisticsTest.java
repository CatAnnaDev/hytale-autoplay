package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Tally;
import fr.catanna.autoplay.world.Tally.Count;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StatisticsTest {
    @TempDir
    Path folder;

    @Test
    void survivesARestart() {
        Tally tally = new Tally(folder.resolve("deep/statistics.tsv"));
        tally.add(Count.DEATHS, 2);
        tally.spend("Harvest", 30, true);
        tally.spend("Harvest", 30, false);
        tally.save(Runnable::run);
        Tally again = new Tally(folder.resolve("deep/statistics.tsv"));
        again.add(Count.DEATHS, 1);
        assertEquals(3, again.total(Count.DEATHS));
        assertEquals(new Tally.Action("Harvest", 60, 1), again.favourites(5).getFirst());
    }

    @Test
    void ranksTheFiveActionsThatTookTheMostTime() {
        Tally tally = new Tally(folder.resolve("statistics.tsv"));
        tally.add(Count.SECONDS, 200);
        List.of("Hunt", "Heal", "Wander", "Harvest", "Survival", "Voyage").forEach(
            action -> tally.spend(action, action.length() * 10, true));
        List<String> lines = Statistics.lines(tally, 4);
        assertEquals(16, lines.size());
        assertEquals("1. Combat  40%  1 min  x1", lines.get(11));
        assertTrue(lines.contains("COFFRES FOUILLES  4"));
    }

    @Test
    void writesDurationsAndDistancesForHumans() {
        assertEquals("59 s", Statistics.duration(59));
        assertEquals("12 min", Statistics.duration(725));
        assertEquals("2 h 05", Statistics.duration(7500));
        assertEquals("950 blocs", Statistics.distance(950));
    }
}
