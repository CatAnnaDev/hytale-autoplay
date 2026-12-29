package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;
import java.util.List;

record Flask(String item, Kind kind, int rank, float seconds, float rest, double flat, double now, double later) {
    enum Kind { HEALTH, ANTIDOTE, STAMINA, ENERGY }

    static final String HEALTH = "Potion_Health";
    static final String STAMINA = "Potion_Stamina";
    static final String ENERGY = "Potion_Signature";
    static final String ANTIDOTE = "Potion_Antidote";
    static final float SETTLING_SECONDS = 5;

    private static final float GULP = 1.5f;
    private static final float SWIG = 0.5f;
    private static final float SLOW = 3;
    private static final float HEALTH_REST = 15;
    private static final float STAMINA_REST = 30;

    static final List<Flask> ALL = List.of(
        new Flask("Bandage_Crude", Kind.HEALTH, 0, 0.2f, 0, 25, 0, 0),
        health("_Lesser", 1, 0.15, 0.15), health("_Small", 2, 0.15, 0.30), health("", 3, 0.25, 0.35),
        health("_Greater", 4, 0.25, 0.50), health("_Large", 5, 0.35, 0.55),
        new Flask(ANTIDOTE, Kind.ANTIDOTE, 1, GULP, 0, 0, 0, 0),
        stamina("_Lesser", 1, 0.30), stamina("_Small", 2, 0.45), stamina("", 3, 0.45),
        stamina("_Greater", 4, 0.75), stamina("_Large", 5, 0.90),
        energy("_Lesser", 1, 0.30), energy("_Small", 2, 0.45), energy("", 3, 0.60),
        energy("_Greater", 4, 0.75), energy("_Large", 5, 0.90));

    private static Flask health(String size, int rank, double now, double later) {
        return new Flask(HEALTH + size, Kind.HEALTH, rank, GULP, HEALTH_REST, 0, now, later);
    }

    private static Flask stamina(String size, int rank, double now) {
        return new Flask(STAMINA + size, Kind.STAMINA, rank, SWIG, STAMINA_REST, 0, now, 0);
    }

    private static Flask energy(String size, int rank, double later) {
        return new Flask(ENERGY + size, Kind.ENERGY, rank, SLOW, 0, 0, 0, later);
    }

    static boolean known(Kind kind, String item) {
        for (Flask flask : ALL) {
            if (flask.kind == kind && flask.item.equals(item)) {
                return true;
            }
        }
        return false;
    }

    static int stock(Kind kind, Supplies supplies) {
        int stock = 0;
        for (Flask flask : ALL) {
            if (flask.kind == kind) {
                stock += supplies.count(new MaterialQuantity(flask.item, null, null, 1, null));
            }
        }
        return stock;
    }
}
