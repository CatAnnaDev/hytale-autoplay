package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.items.Scene;
import fr.catanna.autoplay.world.Self;
import java.util.List;

final class Dram {
    private static final double FORMIDABLE = 150;

    private final Kit kit;
    private String flask;

    Dram(Kit kit) {
        this.kit = kit;
    }

    boolean sip(float delta, Self self, Scene scene) {
        String drunk = kit.hands() == null || flask == null && kit.weapons().committed()
            ? null : kit.hands().drink(delta, self, scene);
        if (drunk != null && !drunk.equals(flask)) {
            kit.weapons().lower(self);
            kit.voice().say(self, "Boit " + Names.pretty(drunk));
            kit.voice().note("Autoplay drinks %s, health %.0f, foe at %.1f, pressure %.1f".formatted(
                drunk, kit.threats().health(self), scene.gap(), scene.pressure()));
        }
        flask = drunk;
        return drunk != null;
    }

    void forget() {
        flask = null;
    }

    Scene scene(Self self, List<Foe> foes, boolean fleeing) {
        double gap = Double.POSITIVE_INFINITY;
        double pressure = 0;
        double toughness = 0;
        boolean shot = false;
        for (Foe foe : foes) {
            if (!foe.hunting()) {
                continue;
            }
            gap = Math.min(gap, kit.threats().locate(self, foe).distance(self.position()));
            pressure += foe.bite().perSecond();
            toughness += foe.health();
            shot |= foe.bite().ranged();
        }
        return new Scene(gap, pressure, shot, fleeing, toughness >= FORMIDABLE);
    }
}
