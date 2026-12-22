/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.moon.station;

import de.datenente.cyberente.moon.station.StationSite.ChunkPos;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;

/** Reads and changes the chunks of a site, one after the other and each on the thread of its region. */
final class StationChunks {

    private static final long SNAPSHOT_INTERVAL_TICKS = 1L;
    private static final long PLACE_INTERVAL_TICKS = 3L;

    private final TaskScheduler scheduler;

    StationChunks(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    /** One block to place, at world coordinates. */
    record Placement(BlockPos pos, BlockData data) {}

    /** Loads (or generates) the chunks and takes their snapshots. */
    CompletableFuture<Map<ChunkPos, ChunkSnapshot>> snapshots(World world, List<ChunkPos> chunks) {
        Map<ChunkPos, ChunkSnapshot> snapshots = new ConcurrentHashMap<>();
        return forEach(world, chunks, SNAPSHOT_INTERVAL_TICKS, chunk -> {
                    ChunkSnapshot snapshot = chunk.getChunkSnapshot(false, false, false);
                    snapshots.put(new ChunkPos(chunk.getX(), chunk.getZ()), snapshot);
                })
                .thenApply(ignored -> snapshots);
    }

    /**
     * Places the blocks without physics: nothing flows, falls or pops off while the station is half done.
     *
     * @param finish runs for every chunk after its blocks, on the same thread
     */
    CompletableFuture<Void> place(World world, Map<ChunkPos, List<Placement>> placements, Consumer<Chunk> finish) {
        return forEach(world, placements.keySet(), PLACE_INTERVAL_TICKS, chunk -> {
            for (Placement placement : placements.get(new ChunkPos(chunk.getX(), chunk.getZ()))) {
                BlockPos pos = placement.pos();
                chunk.getBlock(pos.x() & 15, pos.y(), pos.z() & 15).setBlockData(placement.data(), false);
            }
            finish.accept(chunk);
        });
    }

    private CompletableFuture<Void> forEach(
            World world, Collection<ChunkPos> chunks, long intervalTicks, Consumer<Chunk> action) {
        CompletableFuture<?>[] done = new CompletableFuture<?>[chunks.size()];
        int index = 0;
        for (ChunkPos pos : chunks) {
            done[index] = withChunk(world, pos, 1L + index * intervalTicks, action);
            index++;
        }
        return CompletableFuture.allOf(done);
    }

    /** Loading starts on the chunk's region, so the action runs there too (Folia), even if it is loaded already. */
    private CompletableFuture<Void> withChunk(World world, ChunkPos pos, long delayTicks, Consumer<Chunk> action) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        Location location = new Location(world, pos.x() << 4, 0, pos.z() << 4);
        this.scheduler.runAtLater(
                location,
                () -> world.getChunkAtAsync(pos.x(), pos.z(), true)
                        .thenAccept(action)
                        .whenComplete((ignored, error) -> {
                            if (error == null) done.complete(null);
                            else done.completeExceptionally(error);
                        }),
                delayTicks);
        return done;
    }
}
