package fr.catanna.autoplay;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.player.ClientMovement;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PacketFilter;
import com.hypixel.hytale.server.core.io.adapter.PlayerPacketWatcher;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import fr.catanna.autoplay.world.Self;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.logging.Level;
import org.joml.Vector3dc;

final class Recorder {
    private static final int FLUSH_LINES = 60;

    private final HytaleLogger logger;
    private final BufferedWriter brain;
    private final BufferedWriter client;
    private final PacketFilter watch;
    private int lines;

    Recorder(Path debugFolder, HytaleLogger logger) {
        this.logger = logger;
        boolean enabled = Files.isRegularFile(debugFolder.resolve("record"));
        brain = enabled ? open(debugFolder.resolve("motion.tsv")) : null;
        client = enabled ? open(debugFolder.resolve("client.tsv")) : null;
        watch = client == null ? null : PacketAdapters.registerInbound((PlayerPacketWatcher) this::hear);
    }

    void close() {
        if (watch == null) {
            return;
        }
        PacketAdapters.deregisterInbound(watch);
        finish(brain);
        finish(client);
    }

    void note(Self self, Vector3dc velocity, String mode, long nanos) {
        if (brain == null) {
            return;
        }
        Vector3dc at = self.position();
        write(brain, String.format(Locale.ROOT, "%d\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.3f\t%.4f\t%.4f\t%b\t%d\t%s%n",
            System.nanoTime() / 1000, at.x(), at.y(), at.z(), velocity.x(), velocity.y(), velocity.z(),
            self.player().getHeadRotation().yaw(), self.player().getHeadRotation().pitch(),
            self.states().onGround, nanos / 1000, mode));
    }

    private void hear(PlayerRef player, Packet packet) {
        if (packet instanceof ClientMovement movement && movement.velocity != null) {
            write(client, String.format(Locale.ROOT, "%d\t%.3f\t%.3f\t%.3f\t%s\t%b\t%s%n", System.nanoTime() / 1000,
                movement.velocity.x, movement.velocity.y, movement.velocity.z,
                movement.lookOrientation == null ? "" : String.format(Locale.ROOT, "%.4f", movement.lookOrientation.yaw),
                movement.movementStates != null && movement.movementStates.onGround, place(movement)));
        }
    }

    private static String place(ClientMovement movement) {
        if (movement.absolutePosition != null) {
            return String.format(Locale.ROOT, "%.4f %.4f %.4f", movement.absolutePosition.x,
                movement.absolutePosition.y, movement.absolutePosition.z);
        }
        return movement.relativePosition == null ? "" : String.format(Locale.ROOT, "+%d %d %d",
            movement.relativePosition.x, movement.relativePosition.y, movement.relativePosition.z);
    }

    private synchronized void write(BufferedWriter target, String line) {
        try {
            target.write(line);
            if (++lines % FLUSH_LINES == 0) {
                brain.flush();
                client.flush();
            }
        } catch (IOException failure) {
            logger.at(Level.WARNING).withCause(failure).log("Autoplay could not record its motion");
        }
    }

    private synchronized void finish(BufferedWriter target) {
        try {
            target.close();
        } catch (IOException failure) {
            logger.at(Level.WARNING).withCause(failure).log("Autoplay could not close its recording");
        }
    }

    private BufferedWriter open(Path file) {
        try {
            return Files.newBufferedWriter(file);
        } catch (IOException failure) {
            logger.at(Level.WARNING).withCause(failure).log("Autoplay could not open its recording");
            return null;
        }
    }
}
