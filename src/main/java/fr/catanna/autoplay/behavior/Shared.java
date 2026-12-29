package fr.catanna.autoplay.behavior;

import fr.catanna.autoplay.items.Almanac;
import fr.catanna.autoplay.world.Tally;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledExecutorService;

public record Shared(CompletableFuture<Almanac> almanac, ScheduledExecutorService timer, Path memory,
                     Tally tally, Behest behest) {}
