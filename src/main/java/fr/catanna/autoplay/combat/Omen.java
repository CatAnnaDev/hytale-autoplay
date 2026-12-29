package fr.catanna.autoplay.combat;

public enum Omen {
    BLAST("Flame_Quadrant_Charge"),
    RAMPAGE("Out_Of_Control_Effect"),
    CHARGE("Saw_Charge_Effect", "Saw_Charge_Loop_Effect", "Aggressive_Effect", "Aggressive_Effect_HM",
        "Dungeon_Feastmaster_Charging"),
    BREAKDOWN("Mechanical_Breakdown_Effect"),
    SHIELD("Gobliterator_Invulnerability", "Dungeon_Feastmaster_Invulnerable"),
    SWEEP;

    private final String[] effects;

    Omen(String... effects) {
        this.effects = effects;
    }

    static Omen of(String effect) {
        for (Omen omen : values()) {
            for (String known : omen.effects) {
                if (known.equals(effect)) {
                    return omen;
                }
            }
        }
        return null;
    }
}
