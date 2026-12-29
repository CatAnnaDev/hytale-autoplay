package fr.catanna.autoplay.world;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

public interface Survey {
    record Site(String zone, String biome, Set<String> veins, boolean sea, Set<String> game,
                String environment) {
        private static final String ZONE = "Zone";
        private static final String HAMLET = "_Village";
        private static final String VILLAGE = "Village_";

        public Site(String zone, String biome, Set<String> veins, boolean sea) {
            this(zone, biome, veins, sea, Set.of());
        }

        public Site(String zone, String biome, Set<String> veins, boolean sea, Set<String> game) {
            this(zone, biome, veins, sea, game, "");
        }

        public Site deserted() {
            return new Site(zone, village() ? "" : biome, veins, sea, Set.of(), "");
        }

        public boolean offers(String riches) {
            return veins.contains(riches) || biome.contains(riches);
        }

        public boolean hosts(Collection<String> roles) {
            return !Collections.disjoint(game, roles)
                || village() && roles.stream().anyMatch(this::settles);
        }

        public boolean village() {
            return biome.contains(VILLAGE) || environment.endsWith(HAMLET);
        }

        private boolean settles(String role) {
            String clan = clan(role);
            return biome.contains(VILLAGE + clan) || environment.endsWith("_" + clan + HAMLET);
        }

        private static String clan(String role) {
            int end = role.indexOf('_');
            return end < 0 ? role : role.substring(0, end);
        }

        public int rank() {
            int digit = zone.startsWith(ZONE) && zone.length() > ZONE.length()
                ? Character.digit(zone.charAt(ZONE.length()), 10) : 0;
            return Math.max(0, digit);
        }
    }

    double UNCHARTED = -1;

    Site at(int x, int z);

    default double hardship(int x, int z) {
        return UNCHARTED;
    }
}
