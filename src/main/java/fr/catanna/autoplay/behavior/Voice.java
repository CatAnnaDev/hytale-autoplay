package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Plan;
import fr.catanna.autoplay.world.Self;
import java.util.List;

public interface Voice {
    void say(Self self, String now);

    void plan(Self self, Plan plan);

    void gauges(Self self, List<String> lines);

    default void agenda(List<String> lines) {}

    default void statistics(Self self, List<String> lines) {}

    void note(String text);
}
