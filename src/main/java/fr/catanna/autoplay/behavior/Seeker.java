package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Codex;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Scarcity;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Habitat;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Seeker {
    private static final List<String> DUG = List.of(Goals.MINED, "Rock", "Rubble", "Plant_Crop_Mushroom");

    private static final double NEARBY = 24;
    private static final double NEARBY_COST = 90;

    private final Kit kit;
    private final Harvest harvest;
    private final Expedition expedition;
    private final Voyage voyage;
    private final Opportunity opportunity;
    private final Bargain bargain;
    private final Adventures adventures;
    private final Homecoming homecoming;
    private final Scarcity scarcity;

    Seeker(Kit kit, Harvest harvest, Expedition expedition, Voyage voyage, Opportunity opportunity, Bargain bargain,
           Adventures adventures, Homecoming homecoming, Scarcity scarcity) {
        this.kit = kit;
        this.harvest = harvest;
        this.expedition = expedition;
        this.voyage = voyage;
        this.opportunity = opportunity;
        this.bargain = bargain;
        this.adventures = adventures;
        this.homecoming = homecoming;
        this.scarcity = scarcity;
    }

    boolean gather(Self self, Almanac almanac, Step.Gather gather) {
        String material = Progression.name(gather.material());
        IntSet able = Prospector.breakable(self, almanac.sources().blocksFor(gather.material()), Tools.MAX_HITS);
        if (able.isEmpty()) {
            kit.voice().say(self, "Aucun outil assez bon pour " + material);
            scarcity.miss(gather.material());
            return false;
        }
        boolean found = mined(able) && expedition.closest(self, able, NEARBY, NEARBY_COST)
            || harvest.begin(self, able, gather) || expedition.begin(self, able, Expedition.ANYWHERE);
        if (found) {
            scarcity.find(gather.material());
        }
        if (!found && travel(self, almanac, gather.material())) {
            return true;
        }
        if (!found) {
            scarcity.miss(gather.material());
            if (grown(gather.material()) && homecoming.begin(self)) {
                kit.voice().say(self, "Remonte chercher " + gather.missing() + " " + material);
                return true;
            }
        }
        kit.voice().say(self, (found ? "Recolte " : "Cherche ") + gather.missing() + " " + material);
        return found;
    }

    private static boolean mined(IntSet able) {
        return able.intStream().anyMatch(Prospector::ore);
    }

    private static boolean grown(MaterialQuantity material) {
        String name = material.getItemId() == null ? material.getResourceTypeId() : material.getItemId();
        return DUG.stream().noneMatch(name::startsWith);
    }

    boolean seek(Self self, Almanac almanac, Step.Seek seek) {
        MaterialQuantity material = seek.material();
        if (bargain.begin(self, almanac.codex().market(), material, seek.missing())) {
            scarcity.find(material);
            return true;
        }
        if (travel(self, almanac, material) || almanac.codex().beyond(material) && adventures.raid(self)) {
            return true;
        }
        scarcity.miss(material);
        kit.voice().say(self, "Fouille les environs pour " + seek.missing() + " " + Progression.name(material));
        return false;
    }

    private boolean travel(Self self, Almanac almanac, MaterialQuantity material) {
        Quest quest = Quest.gathering(material.getItemId());
        if (quest == null) {
            quest = Quest.finding(Progression.name(material), homes(almanac.codex(), material));
        }
        if (!voyage.needed(self, quest)) {
            return false;
        }
        if (!opportunity.stockWood(self, almanac)) {
            voyage.begin(self, quest);
        }
        return true;
    }

    private static Set<Habitat> homes(Codex codex, MaterialQuantity material) {
        Set<Habitat> homes = new HashSet<>(codex.habitats(material));
        if (material.getItemId() != null) {
            homes.addAll(codex.stalls(material.getItemId()));
        }
        return homes;
    }
}
