package fr.catanna.autoplay;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class ArchitectureTest {
    private static final Path ROOT = Path.of("src/main/java/fr/catanna/autoplay");
    private static final List<String> LAYERS = List.of("world", "motion", "items", "combat", "behavior", "trial", "");
    private static final Pattern IMPORT =
        Pattern.compile("^import fr\\.catanna\\.autoplay\\.(?:([a-z]+)\\.)?[A-Z]\\w*;", Pattern.MULTILINE);
    private static final Pattern COMMENT = Pattern.compile("^\\s*(//|/\\*)", Pattern.MULTILINE);
    private static final int MAX_LINES = 250;

    private interface Rule {
        void check(String layer, String source, List<String> problems);
    }

    private static List<String> inspect(Rule rule) throws IOException {
        List<String> problems = new ArrayList<>();
        try (Stream<Path> files = Files.walk(ROOT)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                List<String> found = new ArrayList<>();
                rule.check(ROOT.relativize(file.getParent()).toString(), Files.readString(file), found);
                found.forEach(problem -> problems.add(file.getFileName() + " " + problem));
            }
        }
        return problems;
    }

    @Test
    void everyFileLivesInAKnownLayer() throws IOException {
        assertEquals(List.of(), inspect((layer, source, problems) -> {
            if (!LAYERS.contains(layer)) {
                problems.add("is in unknown layer " + layer);
            }
        }));
    }

    @Test
    void layersOnlyLookDown() throws IOException {
        assertEquals(List.of(), inspect((layer, source, problems) -> {
            Matcher matcher = IMPORT.matcher(source);
            while (matcher.find()) {
                String target = matcher.group(1) == null ? "" : matcher.group(1);
                if (LAYERS.indexOf(target) > LAYERS.indexOf(layer)) {
                    problems.add("looks up to " + target);
                }
            }
        }));
    }

    @Test
    void filesStaySmallAndUncommented() throws IOException {
        assertEquals(List.of(), inspect((layer, source, problems) -> {
            if (source.lines().count() > MAX_LINES) {
                problems.add("is longer than " + MAX_LINES + " lines");
            }
            if (COMMENT.matcher(source).find()) {
                problems.add("has comments");
            }
        }));
    }
}
