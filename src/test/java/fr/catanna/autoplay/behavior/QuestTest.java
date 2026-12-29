package fr.catanna.autoplay.behavior;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import fr.catanna.autoplay.world.Survey;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QuestTest {
    @Test
    void namesWhatAVoyageLooksFor() {
        assertEquals("Thorium", Quest.gathering("Ore_Thorium").name());
        assertEquals("Azure", Quest.gathering("Wood_Azure_Trunk").name());
        assertNull(Quest.gathering("Ingredient_Stick"));
        assertNull(Quest.hunting("Hide", Set.of()));
    }

    @Test
    void recognisesAClanByTheEnvironmentAroundItsCamps() {
        Set<String> clan = Set.of("Outlander_Priest", "Eye_Void");
        Survey.Site camp = new Survey.Site("Zone3_Tier2", "Forest_Fir", Set.of("Cobalt"), false, Set.of("Boar"),
            "Env_Zone3_Outlander_Village");
        Survey.Site woods = new Survey.Site("Zone3_Tier2", "Forest_Fir", Set.of("Cobalt"), false, Set.of("Boar"),
            "Env_Zone3_Forests");
        assertTrue(Quest.hunting("Shadoweave", clan).wanted().test(camp));
        assertTrue(camp.village());
        assertFalse(Quest.hunting("Shadoweave", clan).wanted().test(woods));
        assertFalse(woods.village());
        assertTrue(Quest.raiding("Outlander").wanted().test(camp));
        assertFalse(Quest.raiding("Trork").wanted().test(camp));
        assertFalse(Quest.raiding("Outlander").wanted().test(woods));
    }

    @Test
    void recognisesTheHomeOfItsGame() {
        Survey.Site swamp = new Survey.Site("Zone1_Tier3", "Swamp", Set.of("Iron"), false, Set.of("Spider"));
        assertTrue(Quest.hunting("Sac Venom", Set.of("Spider", "Scorpion")).wanted().test(swamp));
    }
}
