package fr.catanna.autoplay.trial;

import java.util.Arrays;
import java.util.List;

record Check(String probe, List<String> details, boolean atLeast, double bound) {
    private static final String AT_LEAST = ">=";
    private static final String AT_MOST = "<=";

    static Check parse(String text) {
        List<String> words = Arrays.asList(text.strip().split("\\s+"));
        int size = words.size();
        String sign = size > 2 ? words.get(size - 2) : "";
        if (!sign.equals(AT_LEAST) && !sign.equals(AT_MOST)) {
            return new Check(words.getFirst(), words.subList(1, size), true, 1);
        }
        return new Check(words.getFirst(), words.subList(1, size - 2), sign.equals(AT_LEAST),
            Double.parseDouble(words.getLast()));
    }

    boolean holds(double measured) {
        return atLeast ? measured >= bound : measured <= bound;
    }

    String detail(int index) {
        return details.get(index);
    }

    int number(int index) {
        return Integer.parseInt(details.get(index));
    }

    @Override
    public String toString() {
        return "%s %s %s %.0f".formatted(probe, String.join(" ", details), atLeast ? AT_LEAST : AT_MOST, bound);
    }
}
