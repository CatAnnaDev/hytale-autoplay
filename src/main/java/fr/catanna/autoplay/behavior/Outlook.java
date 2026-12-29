package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.items.Prospects;
import fr.catanna.autoplay.items.Scarcity;
import fr.catanna.autoplay.world.Self;

final class Outlook {
    private static final double JOURNEY_SECONDS = 600;

    private Outlook() {}

    static Prospects of(Kit kit, Self self, Scarcity scarcity, Workshop workshop) {
        Almanac almanac = kit.shared().almanac().join();
        int zone = kit.survey().at(
            (int) Math.floor(self.position().x()), (int) Math.floor(self.position().z())).rank();
        return new Prospects(
            material -> scarcity.of(material) + (almanac.codex().abroad(material, zone) ? JOURNEY_SECONDS : 0), material -> scarcity.elusive(material)
            || material.getItemId() != null
            && workshop.cooks(almanac.formula(material.getItemId()), self.position()), scarcity::hopeless, zone);
    }
}
