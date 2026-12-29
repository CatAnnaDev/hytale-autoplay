package fr.catanna.autoplay.world;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

record Manifest(Set<String> blocks, Set<String> troves, Set<String> lairs) {
    private static final int CHUNK = 1 << 20;
    private static final int SLACK = 512;
    private static final byte[] NAME = key("name");
    private static final byte[] TROVE = key("BlockSpawnerId");
    private static final byte[] LAIR = key("SpawnMarker");

    static final class Reader {
        private byte[] bytes = new byte[CHUNK];

        Manifest read(InputStream source) throws IOException {
            int length = 0;
            for (int read = source.read(bytes); read >= 0; read = source.read(bytes, length, bytes.length - length)) {
                length += read;
                if (length == bytes.length) {
                    bytes = Arrays.copyOf(bytes, bytes.length * 2);
                }
            }
            Manifest manifest = new Manifest(new HashSet<>(), new HashSet<>(), new HashSet<>());
            int previousStart = 0;
            int previousEnd = 0;
            for (int at = 0; at < length; at++) {
                if (bytes[at] != '"') {
                    continue;
                }
                Set<String> found = matches(at, length, NAME) ? manifest.blocks
                    : matches(at, length, TROVE) ? manifest.troves : matches(at, length, LAIR) ? manifest.lairs : null;
                int end = close(at + 1, length);
                if (found == null) {
                    at = end;
                    continue;
                }
                int start = opening(end + 1, length);
                if (start < 0) {
                    at = end;
                    continue;
                }
                end = close(start, length);
                if (!Arrays.equals(bytes, previousStart, previousEnd, bytes, start, end)) {
                    found.add(new String(bytes, start, end - start, StandardCharsets.UTF_8));
                    previousStart = found == manifest.blocks ? start : 0;
                    previousEnd = found == manifest.blocks ? end : 0;
                }
                at = end;
            }
            return manifest;
        }

        private boolean matches(int at, int length, byte[] key) {
            return at + key.length <= length && Arrays.equals(bytes, at, at + key.length, key, 0, key.length);
        }

        private int close(int from, int length) {
            int at = from;
            while (at < length && bytes[at] != '"') {
                at += bytes[at] == '\\' ? 2 : 1;
            }
            return Math.min(at, length);
        }

        private int opening(int from, int length) {
            for (int at = from; at < Math.min(length, from + SLACK); at++) {
                if (bytes[at] == '"') {
                    return at + 1;
                }
                if (bytes[at] != ':' && !Character.isWhitespace(bytes[at])) {
                    return -1;
                }
            }
            return -1;
        }
    }

    private static byte[] key(String name) {
        return ('"' + name + '"').getBytes(StandardCharsets.UTF_8);
    }
}
