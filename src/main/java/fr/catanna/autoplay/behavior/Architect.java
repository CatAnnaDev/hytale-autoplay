package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Decor;
import fr.catanna.autoplay.items.Lot;
import fr.catanna.autoplay.items.Manor;
import fr.catanna.autoplay.items.Remodel;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Timber;
import fr.catanna.autoplay.items.Toolkit;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import fr.catanna.autoplay.world.Deed;
import fr.catanna.autoplay.world.Self;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.joml.Vector3i;

final class Architect {
    record Project(Blueprint house, Map<Vector3i, String> relics, List<Vector3i> furniture) {}

    private static final int TIER_AHEAD = 2;
    private static final double BESIDE = 2.5;

    private final Kit kit;
    private final Drafts drafts;
    private int attempt;

    Architect(Kit kit) {
        this.kit = kit;
        drafts = new Drafts(kit);
    }

    String trial() {
        return drafts.trial();
    }

    boolean exhausted() {
        return attempt == 0;
    }

    static boolean due(Deed deed, int tier) {
        int level = Manor.level(deed.house().name());
        return Manor.NAMES.contains(deed.house().name()) && level < Manor.LAST && tier >= level + TIER_AHEAD;
    }

    boolean found(Self self, Almanac almanac, Reserves reserves, String trial) {
        if (trial != null && !trial.isEmpty() && !Manor.NAMES.contains(trial)) {
            Blueprint plan = drafts.draw(trial, almanac, reserves);
            return plan != null && open(self, plan, plan);
        }
        Decor decor = drafts.decor(almanac, reserves);
        return decor != null && settle(self, decor.timber(null, item -> almanac.formula(item) != null), 1);
    }

    boolean resettle(Self self, Almanac almanac) {
        Deed deed = kit.records().deed();
        return settle(self, timber(almanac, deed.house()), Manor.level(deed.house().name()) + 1);
    }

    private boolean settle(Self self, Timber timber, int level) {
        int reserve = Manor.LAST - attempt / 2;
        boolean mirrored = attempt % 2 == 1;
        attempt = (attempt + 1) % (2 * (Manor.LAST - level + 1));
        boolean settled = open(self, Manor.design(timber, reserve, mirrored), Manor.design(timber, level, mirrored));
        attempt = settled ? 0 : attempt;
        return settled;
    }

    private boolean open(Self self, Blueprint reserve, Blueprint start) {
        Vector3i bench = kit.stations().locate(self, Annex.WORKBENCH);
        Lot lot = bench == null ? null : Lot.find(new WorldSite(kit), reserve, start, bench);
        if (lot == null) {
            kit.voice().note("Autoplay finds no ground for " + reserve.name());
            return false;
        }
        kit.records().deed().open(lot.house());
        Vector3i corner = lot.house().box().min();
        kit.voice().say(self, "Choisit un terrain pour sa maison");
        kit.voice().note("Autoplay founds %s at %d %d %d, room for %s, %d blocks, cost %.1f".formatted(
            lot.house().name(), corner.x, corner.y, corner.z, reserve.name(), lot.house().pieces().size(), lot.cost()));
        return true;
    }

    private static Timber timber(Almanac almanac, Blueprint house) {
        return Decor.of(house).timber(house, item -> almanac.formula(item) != null);
    }

    Project expand(Almanac almanac) {
        Blueprint house = kit.records().deed().house();
        Timber timber = timber(almanac, house);
        Remodel.Frame frame = Remodel.survey(house, timber);
        int level = Manor.level(house.name());
        if (frame == null) {
            kit.voice().note("Autoplay does not recognize its own house");
            return null;
        }
        Project best = null;
        boolean lasting = false;
        for (Remodel.Frame choice : level == 1 ? List.of(frame, frame.flipped()) : List.of(frame)) {
            Project project = project(house, timber, choice, level + 1);
            boolean lasts = project != null && project(house, timber, choice, Manor.LAST) != null;
            if (project != null && (best == null || lasts && !lasting
                || lasts == lasting && project.furniture.size() < best.furniture.size())) {
                best = project;
                lasting = lasts;
            }
        }
        return best;
    }

    private Project project(Blueprint house, Timber timber, Remodel.Frame frame, int level) {
        WorldSite site = new WorldSite(kit);
        Remodel remodel = Remodel.merge(house, frame.place(timber, level));
        Set<Vector3i> own = house.occupied();
        Lot.Extension extension = remodel == null ? null : Lot.extend(site,
            Manor.design(timber, level, frame.mirrored()), frame.turn(), frame.shift(), remodel.house(), own::contains);
        if (extension == null) {
            return null;
        }
        Map<Vector3i, String> relics = new HashMap<>(remodel.relics());
        Set<Vector3i> furniture = new HashSet<>();
        for (Vector3i cell : extension.obstacles()) {
            String item = site.label(cell);
            if (!Toolkit.precious(item)) {
                relics.put(cell, item);
                continue;
            }
            Vector3i owner = owner(cell, item, site);
            if (owner == null) {
                return null;
            }
            furniture.add(owner);
        }
        return new Project(extension.house(), relics, new ArrayList<>(furniture));
    }

    private Vector3i owner(Vector3i cell, String item, WorldSite site) {
        for (String kind : kit.records().kinds()) {
            for (Vector3i place : kit.records().places(kind)) {
                if (place.distance(cell) <= BESIDE && site.label(place).equals(item)) {
                    return place;
                }
            }
        }
        return null;
    }

    void launch(Self self, Project project) {
        kit.records().deed().grow(project.house, project.relics);
        kit.records().prune(Farming.FIELD, field -> project.house.box().contains(field.x, field.y, field.z, 1));
        kit.voice().say(self, "Agrandit sa maison : " + project.house.name());
        kit.voice().note("Autoplay grows its house into %s, %d blocks, %d old ones to remove".formatted(
            project.house.name(), project.house.pieces().size(), project.relics.size()));
    }

    boolean replace(String item, List<Piece> remaining) {
        Deed deed = kit.records().deed();
        Blueprint house = deed.house();
        String other = Manor.NAMES.contains(house.name()) ? Decor.of(house).stopgap(item) : null;
        if (other == null) {
            return false;
        }
        Set<Piece> left = new HashSet<>(remaining);
        deed.revise(new Blueprint(house.name(), house.pieces().stream().map(piece ->
            piece.item().equals(item) && left.contains(piece) ? piece.of(other) : piece).toList(), house.hollow(),
            house.berth()));
        kit.voice().note("Autoplay uses %s instead of %s".formatted(other, item));
        return true;
    }

    void finish() {
        Manor.fields(kit.records().deed().house()).forEach(field -> kit.records().remember(Farming.FIELD, field));
    }
}
