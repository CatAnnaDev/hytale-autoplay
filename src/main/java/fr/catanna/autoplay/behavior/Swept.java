package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.world.Survey;
import java.util.List;

record Swept(Survey survey, List<Camp> camps) implements Survey {
    record Camp(int x, int z, long at) {
        private static final long EMPTY_MILLIS = 1_800_000;
        private static final double RADIUS = 128;

        boolean empty(long now) {
            return now - at < EMPTY_MILLIS;
        }

        boolean covers(int x, int z) {
            return Math.hypot(x - this.x, z - this.z) < RADIUS;
        }
    }

    @Override
    public Site at(int x, int z) {
        Site site = survey.at(x, z);
        if (site != null) {
            for (Camp camp : camps) {
                if (camp.covers(x, z)) {
                    return site.deserted();
                }
            }
        }
        return site;
    }

    @Override
    public double hardship(int x, int z) {
        return survey.hardship(x, z);
    }
}
