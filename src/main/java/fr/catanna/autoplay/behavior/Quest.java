package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.world.Habitat;
import fr.catanna.autoplay.world.Survey;
import java.util.Set;
import java.util.function.Predicate;

record Quest(String name, Predicate<Survey.Site> wanted, boolean game) {
    private static final String TIMBER = "Wood_";
    private static final String TRUNK = "_Trunk";

    static Quest gathering(String item) {
        String riches = riches(item);
        return riches == null ? null : new Quest(riches, site -> site.offers(riches), false);
    }

    static Quest finding(String name, Set<Habitat> homes) {
        return homes.isEmpty() ? null : new Quest(name, site -> homes.contains(Habitat.whole(site.zone()))
            || homes.contains(new Habitat(site.zone(), site.biome())), false);
    }

    static Quest hunting(String name, Set<String> roles) {
        return roles.isEmpty() ? null : new Quest(name, site -> site.hosts(roles), true);
    }

    static Quest raiding(String clan) {
        return new Quest("camp " + clan, site -> site.village() && site.hosts(Set.of(clan + "_")), false);
    }

    static String riches(String item) {
        if (item == null) {
            return null;
        }
        if (item.startsWith(Goals.MINED)) {
            return item.substring(Goals.MINED.length());
        }
        return item.startsWith(TIMBER) && item.endsWith(TRUNK) && item.length() > TIMBER.length() + TRUNK.length()
            ? item.substring(TIMBER.length(), item.length() - TRUNK.length()) : null;
    }
}
