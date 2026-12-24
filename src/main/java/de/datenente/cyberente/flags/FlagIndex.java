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
package de.datenente.cyberente.flags;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.jspecify.annotations.Nullable;

/**
 * All placed flags in memory, found by id, mast block, chunk and world. Thread-safe (Folia: flags of different regions
 * change on different threads); adding a new flag and removing one are atomic.
 */
final class FlagIndex {

    final Map<UUID, FlagData> flags = new ConcurrentHashMap<>();
    final Map<FlagData.BlockKey, UUID> byMast = new ConcurrentHashMap<>();
    final Map<FlagData.ChunkKey, Set<UUID>> byChunk = new ConcurrentHashMap<>();

    @Nullable FlagData get(UUID id) {
        return this.flags.get(id);
    }

    /** Adds a new flag if its block is free and the chunk has less than {@code maxPerChunk}. */
    synchronized FlagRegistry.PlaceResult place(FlagData data, int maxPerChunk) {
        if (this.byMast.containsKey(data.mast())) return FlagRegistry.PlaceResult.OCCUPIED;
        if (this.byChunk.getOrDefault(data.chunk(), Set.of()).size() >= maxPerChunk) {
            return FlagRegistry.PlaceResult.CHUNK_FULL;
        }
        add(data);
        return FlagRegistry.PlaceResult.PLACED;
    }

    void add(FlagData data) {
        this.flags.put(data.id(), data);
        this.byMast.put(data.mast(), data.id());
        this.byChunk
                .computeIfAbsent(data.chunk(), key -> ConcurrentHashMap.newKeySet())
                .add(data.id());
    }

    /** Removes the flag from all maps. Returns null if it was not (or no longer) there. */
    @Nullable FlagData forget(UUID id) {
        synchronized (this) {
            FlagData data = this.flags.remove(id);
            if (data == null) return null;
            this.byMast.remove(data.mast(), id);
            this.byChunk.computeIfPresent(data.chunk(), (key, ids) -> {
                ids.remove(id);
                return ids.isEmpty() ? null : ids;
            });
            return data;
        }
    }

    Optional<FlagData> atMast(Block block) {
        UUID id = this.byMast.get(FlagData.BlockKey.of(block));
        return id == null ? Optional.empty() : Optional.ofNullable(this.flags.get(id));
    }

    /**
     * Flags that lose their hold when the block goes away: the flag on the block itself, and pillar
     * flags up to {@link FlagMasts#MIN_HEIGHT} − 1 blocks above it (the column would be too short).
     */
    List<FlagData> dependingOn(Block block) {
        List<FlagData> result = new ArrayList<>(1);
        atMast(block).ifPresent(result::add);
        for (int i = 1; i < FlagMasts.MIN_HEIGHT; i++) {
            atMast(block.getRelative(BlockFace.UP, i))
                    .filter(flag -> flag.mount() == FlagMount.PILLAR)
                    .ifPresent(result::add);
        }
        return result;
    }

    List<FlagData> inWorld(String world) {
        return this.flags.values().stream()
                .filter(data -> data.world().equals(world))
                .toList();
    }

    Collection<FlagData> all() {
        return List.copyOf(this.flags.values());
    }

    List<FlagData> inChunk(Chunk chunk) {
        Set<UUID> ids = this.byChunk.get(new FlagData.ChunkKey(chunk.getWorld().getName(), chunk.getX(), chunk.getZ()));
        if (ids == null) return List.of();
        return ids.stream().map(this.flags::get).filter(Objects::nonNull).toList();
    }
}
