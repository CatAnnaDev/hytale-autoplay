package fr.catanna.autoplay.items;

import com.hypixel.hytale.server.core.asset.type.item.config.Item;

public record Launcher(String item, boolean repeats, double hit, double combo) {
    public static final String CROSSBOW = "Weapon_Crossbow_";
    public static final double DRAW = 1.25;
    public static final double RECOVERY = 0.25;
    public static final double PREPARE = 0.8;
    public static final double LOAD = 0.3;
    public static final double INTERVAL = 0.3;
    public static final int MAGAZINE = 6;

    private static final int COMBO = 3;
    private static final int MOST_SHOTS = 600;

    static boolean fits(String item) {
        return item.startsWith(Quiver.BOW) || item.startsWith(CROSSBOW);
    }

    static Launcher of(Item item) {
        return item.getId().startsWith(CROSSBOW)
            ? new Launcher(item.getId(), true, Blades.hit(item, "Standard_Projectile_Damage", "Weapon_Crossbow_Damage_Standard_Projectile"),
                Blades.hit(item, "Combo_Projectile_Damage", "Weapon_Crossbow_Damage_Combo_Projectile"))
            : bow(item.getId(), Blades.hit(item, "Primary_Shoot_Damage_Strength_4", "Weapon_Shortbow_Primary_Shoot_Damage"));
    }

    static Launcher bow(String item, double hit) {
        return new Launcher(item, false, hit, hit);
    }

    public double volley(int shots) {
        return hit * (shots - shots / COMBO) + combo * (shots / COMBO);
    }

    public int shots(double health) {
        int shots = 1;
        while (shots < MOST_SHOTS && volley(shots) < health) {
            shots++;
        }
        return shots;
    }

    public double seconds(int shots) {
        return repeats ? Math.ceilDiv(shots, MAGAZINE) * PREPARE + shots * (LOAD + INTERVAL)
            : DRAW + (shots - 1) * (DRAW + RECOVERY);
    }

    public double killing(double health) {
        return seconds(shots(health));
    }

    boolean supplied(double health, int arrows) {
        return arrows >= shots(health);
    }

    double within(double window) {
        int shots = 0;
        while (shots < MOST_SHOTS && seconds(shots + 1) <= window) {
            shots++;
        }
        return volley(shots);
    }

    boolean beats(Launcher other, double health, double window) {
        double own = killing(health);
        double rival = other.killing(health);
        return own <= window || rival <= window ? own < rival : within(window) > other.within(window);
    }
}
