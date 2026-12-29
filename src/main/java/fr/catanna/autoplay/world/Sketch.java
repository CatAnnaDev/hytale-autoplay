package fr.catanna.autoplay.world;

import com.hypixel.hytale.component.Ref;
import com.hypixel.hytale.math.shape.Box;
import com.hypixel.hytale.server.core.asset.type.blockhitbox.BlockBoundingBoxes;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.modules.debug.DebugUtils;
import com.hypixel.hytale.server.core.modules.entity.component.BoundingBox;
import com.hypixel.hytale.server.core.modules.entity.component.TransformComponent;
import com.hypixel.hytale.server.core.universe.world.World;
import com.hypixel.hytale.server.core.universe.world.accessor.SectionReader;
import com.hypixel.hytale.server.core.universe.world.storage.EntityStore;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;
import org.joml.Vector3i;

public final class Sketch implements Marker {
    private static final long BOX_NANOS = 100_000_000L;
    private static final float BOX_SECONDS = 0.13f;
    private static final float CREATURE_SECONDS = 0.28f;
    private static final long STILL_NANOS = 100_000_000L;
    private static final float STILL_SECONDS = 0.13f;
    private static final long TRAIL_NANOS = 300_000_000L;
    private static final float TRAIL_SECONDS = 0.34f;
    private static final double TRAIL_WIDTH = 0.07;
    private static final double BEACON_HEIGHT = 5;
    private static final double BEACON_RANGE = 6;
    private static final double LEAP = 1.6;
    private static final double NEAREST = 0.5;
    private static final double MARCH = 0.25;
    private static final double BEFORE_WALL = 0.8;
    private static final double ORE_LETTERS = 0.3;
    private static final double LETTERS = 0.35;
    private static final double READING_DISTANCE = 9;
    private static final long ZONE_NANOS = 400_000_000L;
    private static final float ZONE_SECONDS = 0.45f;
    private static final double ZONE_WIDTH = 0.03;
    private static final int MOST_EDGES = 160;
    private static final Vector3f ORANGE = new Vector3f(1, 0.5f, 0);
    private static final Box UNIT = Box.cube(new Vector3d(), 1);

    private final Terrain terrain;
    private long boxedAt;
    private long trailedAt;
    private long dugAt;
    private long builtAt;

    public Sketch(World world) {
        terrain = new WorldTerrain(world);
    }

    @Override
    public void block(Self self, Vector3i block) {
        if (!due(boxedAt, STILL_NANOS)) {
            return;
        }
        boxedAt = System.nanoTime();
        SectionReader reader = new SectionReader(self.world().getChunkStore());
        Vector3i origin = Doors.origin(reader, block.x, block.y, block.z);
        BlockType type = BlockType.getAssetMap().getAsset(reader.getBlock(origin.x, origin.y, origin.z));
        BlockBoundingBoxes shape = type == null
            ? null : BlockBoundingBoxes.getAssetMap().getAsset(type.getHitboxTypeIndex());
        Box box = shape == null ? UNIT
            : shape.get(reader.getRotationIndex(origin.x, origin.y, origin.z)).getBoundingBox();
        frame(self, new Vector3d(origin), box, DebugUtils.COLOR_YELLOW, STILL_SECONDS);
        Pen.label(self.world(), origin.x + box.middleX(), origin.y + box.getMax().y() + 0.35,
            origin.z + box.middleZ(), "%s  %.0f m".formatted(type == null ? "?" : title(type.getId()),
                self.position().distance(origin.x, origin.y, origin.z)), DebugUtils.COLOR_YELLOW,
            letters(self, new Vector3d(origin)), STILL_SECONDS);
    }

    @Override
    public void entity(Self self, Ref<EntityStore> entity, boolean hostile) {
        if (due(boxedAt, BOX_NANOS)) {
            boxedAt = System.nanoTime();
            outline(self, entity, "", hostile ? DebugUtils.COLOR_RED : DebugUtils.COLOR_LIME, BOX_SECONDS);
        }
    }

    @Override
    public void creature(Self self, Ref<EntityStore> creature, String label) {
        outline(self, creature, label, DebugUtils.COLOR_RED, CREATURE_SECONDS);
    }

    @Override
    public void deposits(Self self, List<Vector3i> places, float seconds) {
        for (Vector3i place : places) {
            Pen.label(self.world(), place.x + 0.5, place.y + 0.5, place.z + 0.5, "[+]", DebugUtils.COLOR_MAGENTA,
                ORE_LETTERS, seconds);
        }
    }

    @Override
    public void digs(Self self, Supplier<? extends Collection<Vector3i>> cells) {
        if (due(dugAt, ZONE_NANOS)) {
            dugAt = System.nanoTime();
            zone(self, cells.get(), ORANGE);
        }
    }

    @Override
    public void builds(Self self, Supplier<? extends Collection<Vector3i>> cells) {
        if (due(builtAt, ZONE_NANOS)) {
            builtAt = System.nanoTime();
            zone(self, cells.get(), DebugUtils.COLOR_CYAN);
        }
    }

    private void zone(Self self, Collection<Vector3i> cells, Vector3f color) {
        Vector3d eye = eye(self);
        Contour.of(cells).stream().limit(MOST_EDGES).forEach(edge -> {
            Vector3d from = new Vector3d(edge.from());
            Vector3d to = new Vector3d(edge.to());
            double scale = Math.min(clearance(self, from), clearance(self, to));
            Pen.line(self.world(), from.sub(eye).mul(scale).add(eye), to.sub(eye).mul(scale).add(eye), color,
                ZONE_WIDTH * scale, ZONE_SECONDS);
        });
    }

    public void trail(World world, List<Vector3dc> points, String label) {
        if (points.size() < 2 || !due(trailedAt, TRAIL_NANOS)) {
            return;
        }
        trailedAt = System.nanoTime();
        for (int index = 1; index < points.size(); index++) {
            Vector3dc from = points.get(index - 1);
            Vector3dc to = points.get(index);
            Pen.line(world, from, to, tint(from, to), TRAIL_WIDTH, TRAIL_SECONDS);
            DebugUtils.addSphere(world, to, DebugUtils.COLOR_WHITE, 0.16, TRAIL_SECONDS);
        }
        Vector3dc end = points.getLast();
        if (end.distance(points.getFirst()) < BEACON_RANGE) {
            return;
        }
        Pen.line(world, end, new Vector3d(end).add(0, BEACON_HEIGHT, 0), DebugUtils.COLOR_LIME, TRAIL_WIDTH,
            TRAIL_SECONDS);
        Pen.label(world, end.x(), end.y() + 2.2, end.z(), label, DebugUtils.COLOR_LIME, LETTERS, TRAIL_SECONDS);
    }

    private static Vector3f tint(Vector3dc from, Vector3dc to) {
        double rise = to.y() - from.y();
        double run = Math.hypot(to.x() - from.x(), to.z() - from.z());
        return rise > 0.5 ? DebugUtils.COLOR_YELLOW : rise < -0.5 ? DebugUtils.COLOR_MAGENTA
            : run > LEAP && run < 2 * LEAP ? DebugUtils.COLOR_TEAL : DebugUtils.COLOR_CYAN;
    }

    private void outline(Self self, Ref<EntityStore> entity, String label, Vector3f color, float seconds) {
        if (!entity.isValid()) {
            return;
        }
        TransformComponent transform = self.commands().getComponent(entity, TransformComponent.getComponentType());
        BoundingBox bounds = self.commands().getComponent(entity, BoundingBox.getComponentType());
        if (transform == null || bounds == null) {
            return;
        }
        Vector3dc place = transform.getPosition();
        Box box = bounds.getBoundingBox();
        frame(self, place, box, color, seconds);
        if (!label.isEmpty()) {
            Pen.label(self.world(), place.x(), place.y() + box.getMax().y() + 0.4, place.z(), label, color,
                letters(self, place), seconds);
        }
    }

    private void frame(Self self, Vector3dc place, Box box, Vector3f color, float seconds) {
        Vector3d center = new Vector3d(place).add(box.middleX(), box.middleY(), box.middleZ());
        double scale = 1;
        for (int corner = 0; corner < 8; corner++) {
            scale = Math.min(scale, clearance(self, new Vector3d(
                center.x + ((corner & 1) - 0.5) * box.width(), center.y + ((corner >> 1 & 1) - 0.5) * box.height(),
                center.z + ((corner >> 2) - 0.5) * box.depth())));
        }
        center.sub(eye(self)).mul(scale).add(eye(self));
        Pen.box(self.world(), center.x, center.y, center.z, box.width(), box.height(), box.depth(), color, scale,
            seconds);
    }

    private double clearance(Self self, Vector3dc target) {
        Vector3d eye = eye(self);
        double distance = eye.distance(target);
        for (double reached = NEAREST; reached < distance - 1; reached += MARCH) {
            double share = reached / distance;
            if (terrain.at((int) Math.floor(eye.x + (target.x() - eye.x) * share),
                (int) Math.floor(eye.y + (target.y() - eye.y) * share),
                (int) Math.floor(eye.z + (target.z() - eye.z) * share)).solid()) {
                return Math.max(NEAREST, (reached - MARCH) * BEFORE_WALL) / distance;
            }
        }
        return 1;
    }

    private static String title(String id) {
        int state = id.indexOf("_State_Definitions");
        return id.substring(id.startsWith("*") ? 1 : 0, state < 0 ? id.length() : state).replace('_', ' ');
    }

    private static double letters(Self self, Vector3dc place) {
        return LETTERS * Math.clamp(self.position().distance(place) / READING_DISTANCE, 0.25, 1);
    }

    private static Vector3d eye(Self self) {
        return new Vector3d(self.position()).add(0, Self.EYE_HEIGHT, 0);
    }

    private static boolean due(long last, long period) {
        return System.nanoTime() - last >= period;
    }
}
