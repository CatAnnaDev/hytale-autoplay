package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Forecast;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Horizon;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Prospects;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.items.Scarcity;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Supplies;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Survey;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

final class Quarry {
    private static final double TREK = 300;
    private static final double EDGE = 32;

    private final Kit kit;
    private final Hunt hunt;
    private final Stalk stalk;
    private final Voyage voyage;
    private final Scarcity scarcity;
    private final Ground ground;
    private List<MaterialQuantity> wanted = List.of();

    Quarry(Kit kit, Hunt hunt, Stalk stalk, Voyage voyage, Scarcity scarcity) {
        this.kit = kit;
        this.hunt = hunt;
        this.stalk = stalk;
        this.voyage = voyage;
        this.scarcity = scarcity;
        ground = voyage.ground();
    }

    boolean holds(Self self, Almanac almanac, Supplies bag) {
        if (!ground.settled() || Cargo.free(self) == 0) {
            return false;
        }
        Survey.Site home = kit.survey().at(ground.x(), ground.z());
        wanted = wanted(ground.goal(), needs(almanac, bag), bag.count(ground.goal()),
            game -> home.hosts(almanac.spoils().rolesFor(game)));
        boolean held = ground.holds(wanted, System.nanoTime());
        if (!held) {
            kit.voice().say(self, wanted.isEmpty() ? "Chasse finie ici" : "Terrain epuise pour " + names());
            wanted.forEach(scarcity::miss);
        }
        return held;
    }

    Plan ready(Almanac almanac, Supplies stock, Prospects prospects) {
        if (kit.shared().behest().pending()) {
            return null;
        }
        Planner planner = new Planner(almanac, stock, prospects);
        Forecast forecast = new Forecast(almanac, stock);
        for (String goal : Horizon.current(planner.open(Goals.PROGRESSION))) {
            Plan plan = forecast.supplied(goal) ? planner.make(goal, 1) : null;
            if (plan != null && !(plan.step() instanceof Step.Hunt) && !(plan.step() instanceof Step.Seek)) {
                return plan;
            }
        }
        return null;
    }

    boolean search(Self self, Almanac almanac) {
        double away = ground.away(self.position().x(), self.position().z());
        if (away > TREK) {
            voyage.travel(self, new Itinerary.Waypoint(ground.x(), ground.z()), "le terrain de chasse");
            return true;
        }
        for (MaterialQuantity game : wanted) {
            if (hunt.begin(self, almanac.spoils(), game)) {
                scarcity.find(game);
                kit.voice().say(self, "Chasse sur place : " + game.getQuantity() + " " + Progression.name(game));
                return true;
            }
        }
        for (MaterialQuantity game : wanted) {
            if (stalk.begin(self, almanac.spoils(), game, Ground.LEASH)) {
                return true;
            }
        }
        if (kit.legs().arrived() && strays(self, almanac, away)) {
            kit.legs().head(self.position(), ground.x(), ground.z());
        }
        kit.voice().say(self, "Patrouille sur place, cherche " + names());
        return false;
    }

    boolean chase(Self self, Almanac almanac, Step.Hunt chase) {
        MaterialQuantity game = chase.material();
        boolean found = hunt.begin(self, almanac.spoils(), game);
        if (found) {
            scarcity.find(game);
        }
        boolean tracked = !found && stalk.begin(self, almanac.spoils(), game);
        String name = Progression.name(game);
        Quest quest = found || tracked ? null : Quest.hunting(name, almanac.spoils().rolesFor(game));
        if (voyage.needed(self, quest) && !ground.spent(game.getItemId(), System.nanoTime())) {
            voyage.begin(self, quest);
            Satchel bag = new Satchel(self, kit.stations());
            ground.aim(total(chase, needs(almanac, bag), bag.count(game)));
            return true;
        }
        kit.voice().say(self, (found ? "Chasse pour " : tracked ? "Retourne vers le gibier vu pour "
            : "Cherche du gibier pour ") + chase.missing() + " " + name);
        if (!found && !tracked) {
            scarcity.miss(game);
        }
        return found || tracked;
    }

    static MaterialQuantity total(Step.Hunt chase, List<MaterialQuantity> needs, int held) {
        MaterialQuantity game = chase.material();
        int missing = chase.missing();
        for (MaterialQuantity need : needs) {
            missing = need.getItemId().equals(game.getItemId()) ? Math.max(missing, need.getQuantity()) : missing;
        }
        return game.clone(held + missing);
    }

    static List<MaterialQuantity> wanted(MaterialQuantity goal, List<MaterialQuantity> needs, int held,
                                         Predicate<MaterialQuantity> hosted) {
        List<MaterialQuantity> wanted = new ArrayList<>();
        int missing = goal.getQuantity() - held;
        if (missing > 0) {
            wanted.add(goal.clone(missing));
        }
        for (MaterialQuantity need : needs) {
            if (!need.getItemId().equals(goal.getItemId()) && hosted.test(need)) {
                wanted.add(need);
            }
        }
        return wanted;
    }

    private List<MaterialQuantity> needs(Almanac almanac, Supplies bag) {
        return kit.shared().behest().pending() ? List.of() : new Forecast(almanac, bag).game(new Planner(almanac, bag).open(Goals.PROGRESSION));
    }

    private boolean strays(Self self, Almanac almanac, double away) {
        return away > Ground.LEASH || away > EDGE && !kit.survey().at(
            (int) Math.floor(self.position().x()), (int) Math.floor(self.position().z()))
            .hosts(almanac.spoils().rolesFor(ground.goal()));
    }

    private String names() {
        return wanted.stream().map(Progression::name).collect(Collectors.joining(", "));
    }
}
