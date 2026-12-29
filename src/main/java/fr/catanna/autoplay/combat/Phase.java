package fr.catanna.autoplay.combat;

public enum Phase {
    SHIFT("change de forme"), PUMMEL("massue"), SAWS("scies"), FURNACE("fournaise"),
    GLUTTON("Maitre des festins"), FEAST("festin");

    private final String title;

    Phase(String title) {
        this.title = title;
    }

    public static Phase of(String role) {
        if (role.startsWith("Dungeon_Feastmaster_Boss")) {
            return GLUTTON;
        }
        if (role.startsWith("Dungeon_Feastmaster_Feeding")) {
            return FEAST;
        }
        if (!role.startsWith("Goblin_Gobliterator_") || role.contains("Bottom") || role.contains("Barrel")) {
            return null;
        }
        if (role.contains("Transition") || role.contains("Intro")) {
            return SHIFT;
        }
        return role.contains("Phase1") ? PUMMEL : role.contains("Phase2") ? SAWS : role.contains("Phase3") ? FURNACE : null;
    }

    public String title() {
        return title;
    }

    public boolean gobliterator() {
        return this != GLUTTON && this != FEAST;
    }
}
