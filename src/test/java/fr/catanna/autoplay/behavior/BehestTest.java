package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Survey;
import java.nio.file.Path;
import java.util.Set;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BehestTest {
    @TempDir
    private Path folder;

    @Test
    void ordersSurviveARestart() {
        Behest behest = new Behest(folder.resolve("orders.tsv"));
        behest.place("Ore_Adamantite", 2);
        behest.place("Ore_Adamantite", 3);
        behest.assault("Outlander");
        Behest restarted = new Behest(folder.resolve("orders.tsv"));
        assertEquals("Outlander", restarted.raid());
        restarted.raided(null);
        assertEquals("COMMANDE 3 Ore Adamantite", new Behest(folder.resolve("orders.tsv")).title());
    }

    @Test
    void goesToAnotherCampAfterClearingOne() {
        Survey survey = (x, z) -> new Survey.Site("Zone3", "Tier1", Set.of(), false, Set.of(), "Env_Zone3_Outlander_Village");
        new Behest(folder.resolve("orders.tsv")).raided(new Vector3d(100, 70, 100));
        Survey left = new Behest(folder.resolve("orders.tsv")).inhabited(survey);
        assertFalse(Quest.raiding("Outlander").wanted().test(left.at(120, 90)));
        assertTrue(Quest.raiding("Outlander").wanted().test(left.at(400, 90)));
    }

    @Test
    void anOrderHurriesTheBotAtOnceUntilItIsCancelled() {
        Behest behest = new Behest(folder.resolve("orders.tsv"));
        assertFalse(behest.pending());
        behest.place("Ore_Cobalt", 2);
        assertTrue(behest.pending());
        behest.cancel();
        assertFalse(behest.pending());
        behest.assault("Outlander");
        assertTrue(behest.pending());
        behest.raided(null);
        assertFalse(behest.pending());
    }
}
