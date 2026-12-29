package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.motion.Itinerary;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Renewal {
    enum Outcome { NOTHING, SEARCHING, BUSY, REDRAWN }

    private final Kit kit;
    private final Architect architect;
    private final Removal removal;
    private final Purveyor purveyor;
    private final Strays strays;
    private final Voyage voyage;

    Renewal(Kit kit, Architect architect, Removal removal, Purveyor purveyor, Strays strays, Voyage voyage) {
        this.kit = kit;
        this.architect = architect;
        this.removal = removal;
        this.purveyor = purveyor;
        this.strays = strays;
        this.voyage = voyage;
    }

    Outcome pursue(Self self, Almanac almanac, Reserves reserves, int tier) {
        Vector3i surplus = removal.surplus(self);
        if (surplus != null && removal.begin(self, surplus)) {
            return Outcome.BUSY;
        }
        Vector3i camp = strays.camp(self);
        if (camp != null) {
            voyage.travel(self, new Itinerary.Waypoint(camp.x, camp.z), "un ancien camp");
            kit.voice().say(self, "Va demonter un ancien camp");
            return Outcome.BUSY;
        }
        if (!Architect.due(kit.records().deed(), tier)) {
            return tier == Integer.MAX_VALUE && perfect(self, almanac, reserves) ? Outcome.BUSY : Outcome.NOTHING;
        }
        Architect.Project project = architect.expand(almanac);
        if (project == null) {
            return architect.resettle(self, almanac) ? Outcome.REDRAWN
                : architect.exhausted() ? Outcome.NOTHING : Outcome.SEARCHING;
        }
        for (Vector3i place : project.furniture()) {
            if (removal.stands(place)) {
                return removal.begin(self, place) ? Outcome.BUSY : Outcome.NOTHING;
            }
        }
        architect.launch(self, project);
        return Outcome.REDRAWN;
    }

    private boolean perfect(Self self, Almanac almanac, Reserves reserves) {
        Planner planner = new Planner(almanac, reserves);
        for (String goal : planner.open(Goals.MASTERY)) {
            Plan plan = almanac.formula(goal) == null ? null : planner.make(goal, 1);
            if (plan != null && purveyor.procure(self, almanac, reserves, plan)) {
                return true;
            }
        }
        return false;
    }
}
