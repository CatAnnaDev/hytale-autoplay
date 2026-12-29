package fr.catanna.autoplay.world;

public record Habitat(String zone, String biome) {
    private static final String ZONE = "Zone";

    public static Habitat whole(String zone) {
        return new Habitat(zone, "");
    }

    public boolean covers(Survey.Site site) {
        return zone.equals(site.zone()) && (biome.isEmpty() || biome.equals(site.biome()));
    }

    public int rank() {
        int digit = zone.startsWith(ZONE) && zone.length() > ZONE.length()
            ? Character.digit(zone.charAt(ZONE.length()), 10) : 0;
        return Math.max(0, digit);
    }
}
