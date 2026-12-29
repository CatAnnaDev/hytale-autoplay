package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Tally;
import fr.catanna.autoplay.world.Tally.Count;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.joml.Vector3d;

final class Statistics {
    static final int FAVOURITES = 5;

    private static final float SHOW_SECONDS = 1;
    private static final float SAVE_SECONDS = 10;
    private static final double LONGEST_STEP = 4;
    private static final Map<String, String> LABELS = Map.ofEntries(
        Map.entry("Survival", "Combat"), Map.entry("Heal", "Soin"), Map.entry("Harvest", "Recolte"),
        Map.entry("Workshop", "Atelier"), Map.entry("Expedition", "Minage"), Map.entry("Homecoming", "Retour base"),
        Map.entry("Stowage", "Rangement"), Map.entry("Shelter", "Abri"), Map.entry("Refuge", "Refuge"),
        Map.entry("Hunt", "Chasse"), Map.entry("Stalk", "Pistage"), Map.entry("Breach", "Breches"),
        Map.entry("Pilgrimage", "Route du temple"), Map.entry("Devotion", "Temple"), Map.entry("Voyage", "Voyage"),
        Map.entry("Pickup", "Ramassage"), Map.entry("Progression", "Reflexion"), Map.entry("Escape", "Degagement"),
        Map.entry("Wander", "Exploration"), Map.entry("Unearth", "Deterrement"),
        Map.entry("Reclaim", "Affaires perdues"), Map.entry("Scavenge", "Butin"),
        Map.entry("Looting", "Fouille coffres"), Map.entry("Tinker", "Labo gobelin"),
        Map.entry("Quench", "Au feu"), Map.entry("Summons", "Portail"),
        Map.entry("Siege", "Boss"), Map.entry("Delve", "Donjon"), Map.entry("Retreat", "Sortie de portail"), Map.entry("Banquet", "Festin"), Map.entry("Farming", "Ferme"), Map.entry("Gleaning", "Cueillette"),
        Map.entry("Windfall", "Minage au passage"), Map.entry("Lantern", "Eclairage"), Map.entry("Rescue", "Sauvetage"),
        Map.entry("Homestead", "Construction"), Map.entry("Ferry", "Teleporteur"));

    private final Kit kit;
    private final Tally tally;
    private final Vector3d previous = new Vector3d(Double.NaN);
    private String doing = "";
    private float untilShown;
    private float untilSaved = SAVE_SECONDS;

    Statistics(Kit kit) {
        this.kit = kit;
        tally = kit.shared().tally();
    }

    static String label(String mode) {
        return LABELS.getOrDefault(mode, mode);
    }

    void track(float delta, Self self, String mode) {
        tally.add(Count.SECONDS, delta);
        double step = previous.distance(self.position());
        if (step <= LONGEST_STEP) {
            tally.add(Count.BLOCKS_TRAVELLED, step);
        }
        previous.set(self.position());
        tally.spend(mode, delta, !mode.equals(doing));
        doing = mode;
        untilShown -= delta;
        untilSaved -= delta;
        if (untilShown <= 0) {
            untilShown = SHOW_SECONDS;
            kit.voice().statistics(self, lines(tally, kit.records().places(Chronicle.LOOTED).size()));
        }
        if (untilSaved <= 0) {
            untilSaved = SAVE_SECONDS;
            tally.save(kit.shared().timer());
        }
    }

    static List<String> lines(Tally tally, int chests) {
        double seconds = tally.total(Count.SECONDS);
        List<String> lines = new ArrayList<>(List.of("STATISTIQUES",
            "TEMPS DE JEU    " + duration(seconds),
            "DISTANCE        " + distance(tally.total(Count.BLOCKS_TRAVELLED)),
            "MORTS           " + whole(tally, Count.DEATHS),
            "ENNEMIS TUES    " + whole(tally, Count.KILLS),
            "DEGATS SUBIS    " + whole(tally, Count.DAMAGE_TAKEN),
            "BLOCS CASSES    " + whole(tally, Count.BLOCKS_BROKEN),
            "BLOCS POSES     " + whole(tally, Count.BLOCKS_PLACED),
            "FABRICATIONS    " + whole(tally, Count.CRAFTS),
            "COFFRES FOUILLES  " + chests,
            "TOP " + FAVOURITES + " ACTIONS"));
        int rank = 1;
        for (Tally.Action action : tally.favourites(FAVOURITES)) {
            lines.add("%d. %s  %.0f%%  %s  x%d".formatted(rank++, LABELS.getOrDefault(action.name(), action.name()),
                100 * action.seconds() / Math.max(1, seconds), duration(action.seconds()), action.runs()));
        }
        return lines;
    }

    private static long whole(Tally tally, Count count) {
        return Math.round(tally.total(count));
    }

    static String distance(double blocks) {
        return blocks < 1000 ? "%.0f blocs".formatted(blocks) : "%.1f km".formatted(blocks / 1000);
    }

    static String duration(double seconds) {
        long minutes = (long) seconds / 60;
        return seconds < 60 ? "%d s".formatted((long) seconds)
            : minutes < 60 ? "%d min".formatted(minutes) : "%d h %02d".formatted(minutes / 60, minutes % 60);
    }
}
