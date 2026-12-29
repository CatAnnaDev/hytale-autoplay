package fr.catanna.autoplay.items;

record Dish(int regeneration, int meat, int greens) {
    static final Dish NONE = new Dish(0, 0, 0);
    static final int INEDIBLE = 0;

    private static final double DIRE = 0.45;
    private static final double WOUNDED = 0.6;
    private static final int PLAIN = 10;
    private static final int NOURISHING = 20;
    private static final String REGENERATION = "HealthRegen_Buff_T";
    private static final String MEAT = "Meat_Buff_T";
    private static final String GREENS = "FruitVeggie_Buff_T";

    Dish with(String buff) {
        int tier = buff.charAt(buff.length() - 1) - '0';
        return switch (buff.substring(0, buff.length() - 1)) {
            case REGENERATION -> new Dish(Math.max(regeneration, tier), meat, greens);
            case MEAT -> new Dish(regeneration, Math.max(meat, tier), greens);
            case GREENS -> new Dish(regeneration, meat, Math.max(greens, tier));
            default -> this;
        };
    }

    static String[] buffs(int tier) {
        return new String[] {REGENERATION + tier, MEAT + tier, GREENS + tier};
    }

    int relief(Dish active, double vigor) {
        boolean dire = vigor < DIRE;
        int richness = regeneration + meat + greens;
        if (regeneration > active.regeneration && (dire || active.regeneration == 0)) {
            return dire ? NOURISHING + richness : NOURISHING - richness;
        }
        if (active.regeneration > 0 && vigor >= WOUNDED) {
            return INEDIBLE;
        }
        return PLAIN - richness;
    }

    int zest(Dish active) {
        return (meat > active.meat ? meat : 0) + (greens > active.greens ? greens : 0);
    }
}
