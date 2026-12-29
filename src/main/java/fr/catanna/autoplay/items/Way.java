package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import fr.catanna.autoplay.world.Habitat;
import java.util.List;
import java.util.Set;

public record Way(Kind kind, String source, List<MaterialQuantity> cost, Set<Habitat> places, String lock) {
    public enum Kind { CRAFT, SMELT, SALVAGE, BREAK, HUNT, TROVE, TRADE }

    static final String OPEN = "";

    boolean open() {
        return lock.isEmpty();
    }

    boolean found() {
        return switch (kind) {
            case CRAFT, SMELT, SALVAGE -> true;
            case TROVE -> !places.isEmpty() || Troves.beyond(source);
            case BREAK, HUNT, TRADE -> !places.isEmpty();
        };
    }
}
