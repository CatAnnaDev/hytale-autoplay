package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import com.hypixel.hytale.server.core.modules.time.WorldTimeResource;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Horizon;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Planner;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.world.Daylight;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

record Leisure(int tier, int hour, boolean night, double home, int stone, int logs, int free, boolean fit,
               boolean calm, boolean quiet, boolean travelling) {
    private static final int SETTLED_TIER = 2;
    private static final int SUNRISE = 5;
    private static final int LATEST_START = 14;
    private static final double YARD = 48;
    private static final double NEIGHBOURHOOD = 200;
    private static final int STONE = 60;
    private static final int LOGS = 12;
    private static final int ROOM = 6;
    private static final double DANGER_RANGE = 24;
    private static final double ALERT_RANGE = 16;
    private static final MaterialQuantity TRUNKS = new MaterialQuantity(null, Goals.WOOD, null, 1, null);

    static Leisure of(Kit kit, Self self, Almanac almanac, Satchel bag, Reserves reserves, boolean travelling) {
        List<String> open = new Planner(almanac, bag).open(Goals.PROGRESSION);
        Vector3i bench = kit.stations().locate(self, Annex.WORKBENCH);
        return new Leisure(open.isEmpty() ? Integer.MAX_VALUE : Horizon.stage(open),
            self.commands().getResource(WorldTimeResource.getResourceType()).getCurrentHour(), Daylight.night(self),
            bench == null ? Double.POSITIVE_INFINITY : self.position().distance(bench.x, bench.y, bench.z),
            Masonry.bricks(self), reserves.count(TRUNKS), Cargo.free(self), Heal.sturdy(kit, self),
            !kit.threats().near(new Vector3d(self.position()), ALERT_RANGE),
            !kit.threats().near(new Vector3d(self.position()), DANGER_RANGE), travelling);
    }

    boolean begins() {
        return continues() && quiet && tier >= SETTLED_TIER && hour >= SUNRISE && hour <= LATEST_START && home <= YARD
            && stone >= STONE && logs >= LOGS && free >= ROOM;
    }

    boolean eager() {
        return !night && fit && calm && !travelling && tier >= SETTLED_TIER && hour >= SUNRISE && hour <= LATEST_START;
    }

    boolean strayed() {
        return home > YARD;
    }

    int stonesMissing() {
        return Math.max(0, STONE - stone);
    }

    int logsMissing() {
        return Math.max(0, LOGS - logs);
    }

    String obstacle() {
        if (tier < SETTLED_TIER) {
            return "apres le cuivre";
        }
        List<String> causes = new ArrayList<>();
        if (night || hour < SUNRISE || hour > LATEST_START) {
            causes.add("attend le matin");
        }
        if (stonesMissing() > 0) {
            causes.add("manque " + stonesMissing() + " pierres ou terre");
        }
        if (logsMissing() > 0) {
            causes.add("manque " + logsMissing() + " troncs");
        }
        if (strayed()) {
            causes.add("loin de l'etabli");
        }
        if (free < ROOM) {
            causes.add("sac plein");
        }
        if (!calm || !quiet) {
            causes.add("ennemis proches");
        }
        if (!fit) {
            causes.add("blesse");
        }
        return String.join(", ", causes);
    }

    boolean continues() {
        return !night && fit && calm && !travelling && home <= NEIGHBOURHOOD;
    }
}
