package fr.catanna.autoplay.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class DosageTest {
    private static final double FAR = 20;
    private static final double TOUCHING = 2;
    private static final Ailments BITTEN = Ailments.NONE.with("Poison_T1", 16);

    private static List<Flask> stock(String... items) {
        return Flask.ALL.stream().filter(flask -> List.of(items).contains(flask.item())).toList();
    }

    private static Vitals hurt(double health) {
        return new Vitals(health, 100, 1, 1, Ailments.NONE);
    }

    private static Scene fight(double gap, double pressure) {
        return new Scene(gap, pressure, false, false, false);
    }

    private static Scene flight(double gap, double pressure, boolean shot) {
        return new Scene(gap, pressure, shot, true, false);
    }

    private static String choice(Vitals vitals, Scene scene, String... items) {
        Flask flask = Dosage.choose(vitals, scene, stock(items));
        return flask == null ? null : flask.item();
    }

    @Test
    void everyFlaskIsListedOnce() {
        assertEquals(Flask.ALL.size(), Flask.ALL.stream().map(Flask::item).distinct().count());
    }

    @Test
    void healthyBotDrinksNothing() {
        assertFalse(Dosage.needy(hurt(90), Scene.CALM));
        assertNull(choice(hurt(90), Scene.CALM, "Potion_Health", "Potion_Stamina", "Potion_Antidote"));
    }

    @Test
    void calmBotKeepsPotionsForEmergencies() {
        assertNull(choice(hurt(50), Scene.CALM, "Potion_Health"));
        assertEquals("Potion_Health", choice(hurt(30), Scene.CALM, "Potion_Health"));
    }

    @Test
    void picksTheWeakestPotionThatHealsEnough() {
        Vitals strong = new Vitals(34, 100, 1, 1, Ailments.NONE);
        assertEquals("Potion_Health_Greater", choice(strong, Scene.CALM, "Potion_Health", "Potion_Health_Greater"));
        assertEquals("Potion_Health_Greater",
            choice(strong, Scene.CALM, "Potion_Health_Greater", "Potion_Health_Large"));
        assertEquals("Potion_Health", choice(hurt(54), fight(FAR * 5, 5), "Potion_Health", "Potion_Health_Large"));
    }

    @Test
    void delayedHealingCountsOnlyWhenNobodyCanStrike() {
        Flask lesser = stock("Potion_Health_Lesser").getFirst();
        assertEquals(30, Dosage.gain(lesser, hurt(20), Scene.CALM), 1e-9);
        assertEquals(15, Dosage.gain(lesser, hurt(20), fight(TOUCHING, 5)), 1e-9);
    }

    @Test
    void refusesADrinkThatCostsMoreThanItHeals() {
        assertEquals("Potion_Health_Lesser", choice(hurt(30), fight(TOUCHING, 6), "Potion_Health_Lesser"));
        assertNull(choice(hurt(30), fight(TOUCHING, 12), "Potion_Health_Lesser"));
        assertEquals("Potion_Health_Lesser", choice(hurt(30), fight(FAR, 12), "Potion_Health_Lesser"));
    }

    @Test
    void neverSlowsAnEscapeThatWouldBeCaught() {
        assertNull(choice(hurt(30), flight(4, 5, false), "Potion_Health"));
        assertEquals("Potion_Health", choice(hurt(30), flight(7, 5, false), "Potion_Health"));
        assertEquals("Potion_Health", choice(hurt(30), flight(12, 5, true), "Potion_Health"));
        assertEquals("Bandage_Crude", choice(hurt(30), flight(4, 5, false), "Potion_Health", "Bandage_Crude"));
    }

    @Test
    void weakerPotionIsWastedUnderAStrongerOne() {
        Vitals mending = new Vitals(30, 100, 1, 1, Ailments.NONE.with("Potion_Health_Regen", 4));
        assertNull(choice(mending, Scene.CALM, "Potion_Health_Lesser"));
        assertEquals("Bandage_Crude", choice(mending, Scene.CALM, "Potion_Health_Lesser", "Bandage_Crude"));
    }

    @Test
    void curesPoisonThatStillHurts() {
        assertEquals("Potion_Antidote", choice(new Vitals(80, 100, 1, 1, BITTEN), Scene.CALM, "Potion_Antidote"));
        Ailments fading = Ailments.NONE.with("Poison_T1", 6);
        assertNull(choice(new Vitals(80, 100, 1, 1, fading), Scene.CALM, "Potion_Antidote"));
        assertEquals("Potion_Antidote", choice(new Vitals(5, 100, 1, 1, fading), Scene.CALM, "Potion_Antidote"));
    }

    @Test
    void lethalPoisonComesBeforeWounds() {
        String[] both = {"Potion_Antidote", "Potion_Health"};
        assertEquals("Potion_Antidote", choice(new Vitals(15, 100, 1, 1, BITTEN), Scene.CALM, both));
        assertEquals("Potion_Health", choice(new Vitals(30, 100, 1, 1, BITTEN), Scene.CALM, both));
    }

    @Test
    void staminaOnlyInAFightWhenWinded() {
        Vitals winded = new Vitals(100, 100, 0.1, 1, Ailments.NONE);
        assertEquals("Potion_Stamina", choice(winded, fight(TOUCHING, 5), "Potion_Stamina"));
        assertNull(choice(winded, Scene.CALM, "Potion_Stamina"));
        assertNull(choice(winded, flight(TOUCHING, 5, false), "Potion_Stamina"));
    }

    @Test
    void energyOnlyBeforeAHardFight() {
        Vitals empty = new Vitals(100, 100, 1, 0, Ailments.NONE);
        Scene boss = new Scene(28, 5, false, false, true);
        assertEquals("Potion_Signature", choice(empty, boss, "Potion_Signature"));
        assertNull(choice(empty, new Scene(TOUCHING, 5, false, false, true), "Potion_Signature"));
        assertNull(choice(new Vitals(100, 100, 1, 0, Ailments.NONE.with("Potion_Signature_Regen", 20)), boss,
            "Potion_Signature"));
        assertTrue(Dosage.needy(empty, boss));
    }
}
