package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Manor;
import fr.catanna.autoplay.items.Memoirs;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Stock;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Deed;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

final class Diary {
    private static final Set<String> COURSE = Set.of("Harvest", "Workshop", "Expedition", "Homecoming", "Hunt", "Stalk",
        "Voyage", "Progression", "Pickup", "Scavenge", "Lantern", "Ferry");
    private static final double SOON_SECONDS = 10;
    private static final double AMPLE_MEALS = 12;
    private static final double AMPLE_STRIKES = 600;
    private static final double AMPLE_ARROWS = 32;
    private static final double AMPLE_ROOM = 10;
    private static final double AMPLE_HOURS = 6;
    private static final int BAR = 12;

    private final Kit kit;
    private final Heading heading;

    Diary(Kit kit, Heading heading) {
        this.kit = kit;
        this.heading = heading;
    }

    List<String> lines(Self self, String mode) {
        return List.of(course(mode), step(self), asides(), "BESOINS   " + Need.line(needs(self)), wishes(self),
            heading.done().isEmpty() ? "" : "FAIT      " + names(heading.done()));
    }

    private String course(String mode) {
        if (kit.shared().behest().pending()) {
            return "CAP       " + kit.shared().behest().title();
        }
        if (heading.goal() == null) {
            return "CAP       A CHOISIR";
        }
        return "CAP       %s   %d MIN   %s".formatted(Names.pretty(heading.goal()),
            (System.nanoTime() - heading.since()) / 60_000_000_000L,
            COURSE.contains(mode) ? "EN COURS" : "EN PAUSE : " + Statistics.label(mode));
    }

    private String step(Self self) {
        MaterialQuantity material = heading.material();
        if (material == null) {
            return heading.step() == null ? "" : "ETAPE     " + describe(heading.step());
        }
        int owned = new Satchel(self, kit.stations()).count(material);
        return "ETAPE     %s %s   %s".formatted(heading.step() instanceof Step.Hunt ? "Chasse" : "Recolte",
            Progression.name(material), bar(owned, heading.target()));
    }

    static String bar(int owned, int target) {
        int filled = Math.clamp(target <= 0 ? BAR : (long) BAR * owned / target, 0, BAR);
        return "[" + "=".repeat(filled) + "-".repeat(BAR - filled) + "]  " + owned + "/" + target;
    }

    static String describe(Step step) {
        return switch (step) {
            case Step.Gather gather -> "Recolte " + Progression.name(gather.material());
            case Step.Hunt hunt -> "Chasse " + Progression.name(hunt.material());
            case Step.Seek seek -> "Cherche " + Progression.name(seek.material());
            case Step.Craft craft -> "Fabrique " + Names.pretty(craft.formula().output());
            case Step.Smelt smelt -> "Fond " + smelt.times() + " " + Names.pretty(smelt.formula().output());
            case Step.Collect collect -> "Vide " + collect.station();
            case Step.Upgrade upgrade -> "Ameliore " + upgrade.station();
            case Step.Return back -> "Rentre a l'etabli " + back.station();
            case Step.Place place -> "Pose " + Names.pretty(place.item());
        };
    }

    private String asides() {
        return heading.asides().isEmpty() ? "" : "DE COTE   " + heading.asides().stream()
            .map(aside -> Names.pretty(aside.goal()) + " (" + aside.reason() + ")").collect(Collectors.joining("   "));
    }

    private List<Need> needs(Self self) {
        Stock stock = Stock.of(self);
        double vigor = Math.max(0, kit.threats().prospect(self, SOON_SECONDS));
        double dusk = Daylight.night(self) ? 0 : Daylight.untilDusk(self);
        return List.of(new Need("Vie", vigor, "%.0f%%".formatted(100 * vigor)),
            new Need("Repas", stock.meals() / AMPLE_MEALS, "" + stock.meals()),
            new Need("Pioches", stock.strikes() / AMPLE_STRIKES, stock.strikes() + " coups"),
            new Need("Fleches", stock.arrows() / AMPLE_ARROWS, "" + stock.arrows()),
            new Need("Sac", stock.room() / AMPLE_ROOM, stock.room() + " libres"),
            new Need("Nuit", dusk / AMPLE_HOURS, dusk <= 0 ? "maintenant" : "dans %.0f h".formatted(dusk)));
    }

    private String wishes(Self self) {
        List<String> wishes = new ArrayList<>();
        Deed.Stage house = kit.records().deed().stage();
        if (house == Deed.Stage.BUILT) {
            int level = Manor.level(kit.records().deed().house().name());
            if (level < Manor.LAST) {
                wishes.add("agrandir sa maison en " + Manor.NAMES.get(level));
            }
        } else {
            wishes.add((house == Deed.Stage.OPEN ? "finir sa maison"
                    : house == Deed.Stage.GROWING ? "finir d'agrandir sa maison" : "batir une maison")
                + (heading.obstacle().isEmpty() ? "" : " (" + heading.obstacle() + ")"));
        }
        if (Memoirs.due(self)) {
            wishes.add("porter ses souvenirs au temple");
        }
        return wishes.isEmpty() ? "" : "ENVIES    " + String.join(", ", wishes);
    }

    private static String names(List<String> goals) {
        return goals.stream().map(Names::pretty).collect(Collectors.joining(", "));
    }
}
