package fr.catanna.autoplay.combat;

import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import com.hypixel.hytale.server.core.modules.entitystats.asset.DefaultEntityStatTypes;
import fr.catanna.autoplay.world.Self;
import java.util.List;

final class Witness {
    private float health;

    void note(Performance act, Self self, Lookout lookout, List<Foe> foes, boolean dodging) {
        float now = self.commands().getComponent(self.ref(), EntityStatMap.getComponentType())
            .get(DefaultEntityStatTypes.getHealth()).get();
        if (now < health - 1) {
            act.note("HURT%.0f(%s)".formatted(health - now, lookout.testify(self, foes, dodging, act.running())));
        }
        health = now;
    }
}
