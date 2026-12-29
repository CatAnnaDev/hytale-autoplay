package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Scarcity;
import fr.catanna.autoplay.items.Supplies;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import java.util.stream.Collectors;

final class Interlude {
    private final Kit kit;
    private final Forage forage;
    private final Homecoming homecoming;
    private final Opportunity opportunity;
    private final Scarcity scarcity;

    Interlude(Kit kit, Forage forage, Homecoming homecoming, Opportunity opportunity, Scarcity scarcity) {
        this.kit = kit;
        this.forage = forage;
        this.homecoming = homecoming;
        this.opportunity = opportunity;
        this.scarcity = scarcity;
    }

    boolean fill(Self self, Almanac almanac, Supplies outlook) {
        if (forage.spot(self, Hunt.SIGHT)) {
            return true;
        }
        boolean patrolling = forage.patrols(self, scarcity.sought().stream().anyMatch(almanac::huntable));
        if (patrolling && !Daylight.outdoors(self, kit.legs().terrain()) && homecoming.begin(self)) {
            kit.voice().say(self, "Remonte chercher du gibier");
            return true;
        }
        if (!patrolling && opportunity.prepare(self, almanac, outlook)) {
            return true;
        }
        kit.voice().plan(self, null);
        String sought = scarcity.sought().stream().map(Progression::name).collect(Collectors.joining(", "));
        kit.voice().say(self, (patrolling ? "Patrouille" : "Explore") + (sought.isEmpty() ? "" : ", cherche " + sought));
        return false;
    }
}
