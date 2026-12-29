package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Herds;
import fr.catanna.autoplay.combat.Prowess;
import fr.catanna.autoplay.world.Dimension;
import java.util.List;

final class Delegation {
    private Delegation() {}

    static List<Behavior> of(Kit kit, Dimension dimension) {
        Prowess prowess = new Prowess();
        Caution caution = new Caution(kit, prowess, new Dread());
        Pickup pickup = new Pickup(kit, new Litter(), caution);
        Scavenge scavenge = new Scavenge(kit, caution, pickup);
        Herds herds = new Herds();
        Lookout lookout = new Lookout(kit, herds, new Trail(), scavenge);
        Daze daze = new Daze(kit);
        Rescue rescue = new Rescue(kit);
        Quench quench = new Quench(kit);
        Survival survival = new Survival(kit, prowess);
        Heal heal = new Heal(kit);
        Looting looting = new Looting(kit);
        if (dimension == Dimension.DEEPWORKS) {
            Siege siege = new Siege(kit, scavenge);
            return List.of(daze, rescue, quench, lookout, siege, survival, heal, scavenge, looting, pickup, new Delve(kit, siege));
        }
        Retreat retreat = new Retreat(kit);
        Trial trial = new Trial(kit, herds);
        Plunder plunder = new Plunder(kit, new Hunt(kit, herds, caution, scavenge), caution, trial);
        return dimension.robs()
            ? List.of(daze, rescue, quench, lookout, survival, heal, retreat, trial, new Reclaim(kit, pickup), scavenge, looting,
                pickup, plunder,
                new Escape(kit), new Wander(kit))
            : List.of(daze, rescue, quench, lookout, survival, heal, retreat, scavenge, looting, pickup, plunder,
                new Escape(kit),
                new Wander(kit));
    }
}
