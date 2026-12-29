package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.inventory.InventoryComponent;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.modules.entitystats.EntityStatMap;
import fr.catanna.autoplay.combat.Foe;
import fr.catanna.autoplay.items.Atlas;
import fr.catanna.autoplay.items.Cargo;
import fr.catanna.autoplay.items.Endurance;
import fr.catanna.autoplay.items.Goals;
import fr.catanna.autoplay.items.Masonry;
import fr.catanna.autoplay.items.Readiness;
import fr.catanna.autoplay.items.Satchel;
import fr.catanna.autoplay.motion.Breath;
import fr.catanna.autoplay.world.Self;
import fr.catanna.autoplay.world.Survey;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3d;
import org.joml.Vector3i;

final class Overlay {
    private static final float PERIOD_SECONDS = 0.25f;
    private static final float SCAN_SECONDS = 3;
    private static final double SCAN_RADIUS = 20;
    private static final int SHOWN_DEPOSITS = 16;
    private static final int SHOWN_FOES = 4;

    private final Kit kit;
    private final Pulse pulse;
    private final Diary diary;
    private final Atlas atlas = new Atlas();
    private final Vector3d previous = new Vector3d(Double.NaN);
    private IntSet minerals;
    private float elapsed;
    private float untilScan;
    private List<Vector3i> deposits = List.of();

    Overlay(Kit kit, Heading heading) {
        this.kit = kit;
        pulse = new Pulse(kit);
        diary = new Diary(kit, heading);
    }

    void refresh(float delta, Self self, String mode, double millis) {
        elapsed += delta;
        untilScan -= delta;
        if (elapsed < PERIOD_SECONDS) {
            return;
        }
        if (untilScan <= 0 && kit.shared().almanac().isDone()) {
            untilScan = SCAN_SECONDS;
            scan(self);
        }
        List<Foe> foes = kit.threats().watch(0, self);
        double speed = previous.isFinite() ? previous.distance(self.position()) / elapsed : 0;
        previous.set(self.position());
        elapsed = 0;
        kit.voice().agenda(diary.lines(self, mode));
        kit.voice().gauges(self, lines(self, mode, millis, speed, foes));
        kit.marker().deposits(self, deposits, PERIOD_SECONDS + 0.03f);
        for (Foe foe : foes) {
            kit.marker().creature(self, foe.ref(), "%s  %.0f m  %.0f/%.0f  %.1f DPS".formatted(
                Names.pretty(foe.name()), foe.distance(), foe.health(), foe.maxHealth(),
                foe.bite().perSecond()));
        }
    }

    private void scan(Self self) {
        if (minerals == null) {
            minerals = kit.shared().almanac().join().sources().blocksStarting(Goals.MINED);
        }
        List<Vector3i> found = atlas.within(self, minerals, SCAN_RADIUS, SHOWN_DEPOSITS);
        deposits = found;
    }

    private List<String> lines(Self self, String mode, double millis, double speed, List<Foe> foes) {
        List<String> lines = new ArrayList<>();
        lines.add("MODE      " + mode.toUpperCase());
        lines.add("POS       %.1f  %.1f  %.1f".formatted(
            self.position().x(), self.position().y(), self.position().z()));
        lines.add("CAP       %.0f deg   VISEE %.0f deg".formatted(
            Math.toDegrees(self.player().getHeadRotation().yaw()),
            Math.toDegrees(self.player().getHeadRotation().pitch())));
        Survey.Site site = kit.survey().at((int) self.position().x(), (int) self.position().z());
        lines.add("ZONE      " + site.zone() + "   " + site.biome());
        lines.add("GIBIER    %d ESPECES   PRET POUR ZONE %d".formatted(site.game().size(), Readiness.zone(self)));
        lines.add("VITESSE   %.1f b/s   %s".formatted(
            speed, self.states().inFluid ? "NAGE" : self.states().onGround ? "SOL" : "AIR"));
        lines.add("VIE       %.0f   SOUFFLE %.1f/10".formatted(kit.threats().health(self), Breath.left(self.commands().getComponent(self.ref(), EntityStatMap.getComponentType()))));
        lines.add(pulse.read(self));
        lines.add("MAIN      " + held(self));
        lines.add("PIOCHES   %d COUPS   BLOCS %d   SAC %d LIBRES".formatted(
            Endurance.strikes(self), Masonry.bricks(self), Cargo.free(self)));
        lines.add("ROUTE     " + kit.legs().status());
        lines.add("MEMOIRE   %d BASES  %d TOMBES  %d OBJETS RANGES".formatted(kit.records().bases(),
            kit.records().graves().size(), kit.records().hoard().items()));
        lines.add("MINERAIS  %d A MOINS DE %.0f M".formatted(deposits.size(), SCAN_RADIUS));
        lines.add("CERVEAU   %.2f MS / TICK".formatted(millis));
        lines.add("MENACES   " + foes.size());
        for (Foe foe : foes.subList(0, Math.min(SHOWN_FOES, foes.size()))) {
            lines.add("  %s %s  %.0f M  %.0f PV".formatted(
                foe.hunting() ? "!!" : "--", Names.pretty(foe.name()), foe.distance(), foe.health()));
        }
        return lines;
    }

    private static String held(Self self) {
        InventoryComponent.Hotbar hotbar =
            self.commands().getComponent(self.ref(), InventoryComponent.Hotbar.getComponentType());
        ItemStack stack = hotbar.getInventory().getItemStack((short) Math.max(0, hotbar.getActiveSlot()));
        return ItemStack.isEmpty(stack) ? "VIDE"
            : "%s  %.0f%%".formatted(Names.pretty(stack.getItemId()), 100 * Satchel.condition(stack));
    }
}
