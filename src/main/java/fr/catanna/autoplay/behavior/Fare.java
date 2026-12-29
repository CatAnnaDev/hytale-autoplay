package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Pads;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.world.Chronicle;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import org.joml.Vector3i;

final class Fare {
    private static final double METERS_PER_SECOND = 2.4;
    private static final int PAIR = 2;
    private static final int THORIUM = Goals.tier("Thorium");
    private static final Vector3i LEDGER = new Vector3i(0, -1, 0);

    private Fare() {}

    static void walked(Chronicle records, int x, int z, double meters) {
        if (records.kinds().stream().filter(Chronicle::settlement)
            .noneMatch(kind -> records.places(kind).stream().anyMatch(place -> place.x == x && place.z == z))) {
            return;
        }
        int before = meters(records);
        records.remember(Chronicle.COMMUTE, LEDGER);
        records.grade(LEDGER, before + (int) meters);
    }

    static int meters(Chronicle records) {
        return records.knows(Chronicle.COMMUTE, LEDGER) ? records.tier(LEDGER) : 0;
    }

    static boolean due(int meters, double price) {
        return meters / METERS_PER_SECOND >= price;
    }

    static Plan plan(Kit kit, Self self, Planner planner) {
        int walked = meters(kit.records());
        if (walked == 0 || !Satchel.lacks(self, Pads.ITEM) || kit.records().places(Chronicle.PAD).size() >= PAIR
            || !equipped(planner.open(Goals.PROGRESSION)) || !due(walked, planner.seconds(Pads.ITEM))) {
            return null;
        }
        int missing = PAIR - kit.records().places(Chronicle.PAD).size();
        return Pads.room(self, missing) ? planner.make(Pads.ITEM, missing) : null;
    }

    static boolean equipped(List<String> open) {
        return open.isEmpty() || Goals.tier(open.getFirst()) > THORIUM;
    }
}
