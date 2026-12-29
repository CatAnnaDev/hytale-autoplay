package fr.catanna.autoplay.items;

record Ascent(String bench, int level) {
    private static final String MARK = " niveau ";

    static String name(String bench, int level) {
        return bench + MARK + level;
    }

    static Formula formula(Lore lore, String station, int level) {
        return new Formula(name(lore.stationItem(station), level + 1), 1, station, false,
            lore.upgrade(station, level), null, level);
    }

    static Ascent of(String goal) {
        int mark = goal.lastIndexOf(MARK);
        return mark < 0 ? null
            : new Ascent(goal.substring(0, mark), Integer.parseInt(goal.substring(mark + MARK.length())));
    }
}
