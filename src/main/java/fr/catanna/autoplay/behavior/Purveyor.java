package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Bill;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.items.Reserves;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.items.Tools;
import fr.catanna.autoplay.world.Self;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.List;

final class Purveyor {
    private static final String DIRT = "Soil_Dirt";
    private static final String PURPOSE = "Maison";

    private final Kit kit;
    private final Harvest harvest;
    private final Expedition expedition;
    private final Stowage stowage;
    private final Progression progression;

    Purveyor(Kit kit, Harvest harvest, Expedition expedition, Stowage stowage, Progression progression) {
        this.kit = kit;
        this.harvest = harvest;
        this.expedition = expedition;
        this.stowage = stowage;
        this.progression = progression;
    }

    boolean stock(Self self, Almanac almanac, Reserves reserves, Leisure leisure) {
        return leisure.stonesMissing() > 0
                && procure(self, almanac, reserves, plan(Bill.exactly(DIRT), leisure.stonesMissing()))
            || leisure.logsMissing() > 0 && procure(self, almanac, reserves,
                plan(new MaterialQuantity(null, Goals.WOOD, null, 1, null), leisure.logsMissing()));
    }

    boolean procure(Self self, Almanac almanac, Reserves reserves, Plan plan) {
        List<Step.Gather> stored = reserves.lacking(plan.step());
        if (!stored.isEmpty() && stowage.fetch(self, stored)) {
            kit.voice().plan(self, plan);
            return true;
        }
        if (!(plan.step() instanceof Step.Gather gather)) {
            return progression.perform(self, almanac, plan);
        }
        IntSet able = Prospector.wild(
            Prospector.breakable(self, almanac.sources().blocksFor(gather.material()), Tools.MAX_HITS));
        if (able.isEmpty() || !harvest.begin(self, able, gather) && !expedition.begin(self, able, Expedition.ANYWHERE)) {
            return false;
        }
        kit.voice().plan(self, plan);
        kit.voice().say(self, "Maison : recolte " + gather.missing() + " " + Progression.name(gather.material()));
        return true;
    }

    private static Plan plan(MaterialQuantity material, int missing) {
        return new Plan(new Step.Gather(material, missing), List.of(PURPOSE), List.of(), List.of());
    }
}
