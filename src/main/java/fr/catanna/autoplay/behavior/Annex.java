package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Chests;
import fr.catanna.autoplay.items.Step;
import fr.catanna.autoplay.world.Self;
import org.joml.Vector3i;

final class Annex {
    static final String WORKBENCH = "Workbench";
    private static final int MAX_INSTALLS = 3;
    private static final double YARD = 16;

    private final Kit kit;
    private final Workshop workshop;
    private int installs;

    Annex(Kit kit, Workshop workshop) {
        this.kit = kit;
        this.workshop = workshop;
    }

    void reset() {
        installs = 0;
    }

    boolean install(Self self) {
        Vector3i bench = kit.stations().locate(self, WORKBENCH);
        if (installs >= MAX_INSTALLS || bench == null || !kit.records().based(bench)
            || self.position().distance(bench.x, bench.y, bench.z) > YARD
            || !Handicraft.secure(kit, self, Chests.ITEM)
            || !workshop.begin(self, new Step.Place(Chests.ITEM, WORKBENCH))) {
            return false;
        }
        installs++;
        kit.voice().say(self, "Pose un coffre");
        return true;
    }
}
