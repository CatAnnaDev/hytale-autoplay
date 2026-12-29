package fr.catanna.autoplay.items;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hypixel.hytale.server.core.util.FillerBlockUtil;
import fr.catanna.autoplay.world.Blueprint;
import fr.catanna.autoplay.world.Blueprint.Piece;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.joml.Vector3i;

public final class Prefab {
    private static final String EMPTY = "Empty";
    private static final String BED = "_Bed";

    private Prefab() {}

    public static Blueprint read(String name, Reader source, UnaryOperator<String> substitute) {
        JsonObject root = JsonParser.parseReader(source).getAsJsonObject();
        int ground = number(root, "anchorY");
        JsonArray blocks = root.getAsJsonArray("blocks");
        Map<Vector3i, List<Vector3i>> covers = new HashMap<>();
        List<JsonObject> origins = new ArrayList<>(blocks.size());
        Set<Vector3i> hollow = new HashSet<>();
        List<Vector3i> berth = new ArrayList<>();
        for (JsonElement element : blocks) {
            JsonObject block = element.getAsJsonObject();
            Vector3i cell = cell(block, ground);
            if (cell.y < 0) {
                continue;
            }
            int filler = number(block, "filler");
            String kind = block.get("name").getAsString();
            if (kind.equals(EMPTY)) {
                hollow.add(cell);
            } else if (filler != 0) {
                Vector3i origin = new Vector3i(cell).sub(FillerBlockUtil.unpackX(filler),
                    FillerBlockUtil.unpackY(filler), FillerBlockUtil.unpackZ(filler));
                covers.computeIfAbsent(origin, key -> new ArrayList<>()).add(cell);
            } else {
                origins.add(block);
            }
        }
        List<Piece> pieces = new ArrayList<>(origins.size());
        for (JsonObject block : origins) {
            Vector3i cell = cell(block, ground);
            String kind = block.get("name").getAsString();
            List<Vector3i> others = covers.getOrDefault(cell, List.of());
            String item = cell.y == 0 && Toolkit.natural(kind) ? Blueprint.ANY : substitute.apply(kind);
            if (item != null && (cell.y == 0 || !item.equals(Blueprint.ANY))) {
                boolean single = item.equals(Chests.ITEM);
                pieces.add(new Piece(cell, item, number(block, "rotation"), single ? List.of() : List.copyOf(others)));
                hollow.addAll(single ? others : List.of());
                continue;
            }
            hollow.add(cell);
            hollow.addAll(others);
            if (Blueprint.base(kind).endsWith(BED)) {
                berth.add(cell);
                berth.addAll(others);
            }
        }
        hollow.removeIf(cell -> cell.y == 0);
        return new Blueprint(name, List.copyOf(pieces), hollow, berth);
    }

    private static Vector3i cell(JsonObject block, int ground) {
        return new Vector3i(number(block, "x"), number(block, "y") - ground, number(block, "z"));
    }

    private static int number(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null ? 0 : value.getAsInt();
    }
}
