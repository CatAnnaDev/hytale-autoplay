package fr.catanna.autoplay.combat;

import com.hypixel.hytale.logger.HytaleLogger;
import java.util.logging.Level;

final class Misfire {
    static final float PATIENCE_SECONDS = 8;
    static final long REST_NANOS = 10_000_000_000L;
    private static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    private float fruitless;
    private long triedAt;
    private long jammedAt;
    private boolean jammed;

    void pass(float delta, boolean loosed, long now) {
        fruitless = loosed || now - triedAt > REST_NANOS ? 0 : fruitless + delta;
        triedAt = now;
        if (fruitless > PATIENCE_SECONDS) {
            fruitless = 0;
            jammed = true;
            jammedAt = now;
            LOGGER.at(Level.INFO).log("Autoplay aims for too long without a shot, changes weapon");
        }
    }

    boolean jammed(long now) {
        jammed &= now - jammedAt < REST_NANOS;
        return jammed;
    }
}
