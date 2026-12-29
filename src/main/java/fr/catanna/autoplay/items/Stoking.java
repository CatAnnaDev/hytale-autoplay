package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.inventory.MaterialQuantity;

final class Stoking {
    private static final int SMELTS_PER_FUEL = 2;
    private static final float LOG_SECONDS = 9;
    private static final String FUEL = "Fuel";

    private Stoking() {}

    static MaterialQuantity fuel(Formula formula, int smelts) {
        int logs = formula.recipe() == null ? Math.ceilDiv(smelts, SMELTS_PER_FUEL)
            : (int) Math.ceil(formula.recipe().getTimeSeconds() * smelts / LOG_SECONDS);
        return new MaterialQuantity(null, FUEL, null, Math.max(1, logs), null);
    }
}
