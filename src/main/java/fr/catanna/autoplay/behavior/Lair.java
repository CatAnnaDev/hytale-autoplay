package fr.catanna.autoplay.behavior;

import com.hypixel.hytale.server.core.universe.world.World;
import fr.catanna.autoplay.world.Dens;
import fr.catanna.autoplay.world.Self;
import java.util.List;
import java.util.concurrent.CompletableFuture;

final class Lair {
    private static final double RANGE = 16_000;
    private static final double ROOM = 20;

    private final CompletableFuture<List<Dens.Den>> search;

    Lair(World world, String name, Self self) {
        double x = self.position().x();
        double z = self.position().z();
        search = CompletableFuture.supplyAsync(() -> Dens.around(world, name, x, z, RANGE)).exceptionally(failure -> List.of());
    }

    static boolean names(String order) {
        return order.indexOf('_') > 0;
    }

    static String clan(String order) {
        return names(order) ? order.substring(0, order.indexOf('_')) : order;
    }

    boolean answered() {
        return search.isDone();
    }

    Dens.Den nearest() {
        List<Dens.Den> dens = search.join();
        return dens.isEmpty() ? null : dens.getFirst();
    }

    static boolean inside(Dens.Den den, Self self) {
        return beats(den).stream().anyMatch(room -> room.away(self) < ROOM);
    }

    static List<Beat> beats(Dens.Den den) {
        return den.rooms().stream().map(room -> new Beat(room.x, room.y, room.z)).toList();
    }
}
