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

import de.datenente.cyberente.hibernate.database.FlagDatabase;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * All placed flags: places and removes them and keeps memory ({@link FlagIndex}, loaded once at startup), database and
 * spawned models ({@link FlagSpawner}) in step.
 */
public final class FlagRegistry {

    public enum PlaceResult {
        PLACED,
        NOT_LOADED,
        OCCUPIED,
        CHUNK_FULL,
        /** The cloth would hang in solid blocks. */
        BLOCKED
    }

    /** What happens when a flag is removed. */
    public enum Removal {
        /** Drops the flag item, with sound and particles. */
        DROP(true, true),
        /** Sound and particles, but no item (creative mode). */
        NO_DROP(false, true),
        /** Only drops the flag item (fire, explosions …). */
        DROP_SILENTLY(true, false);

        private final boolean dropsItem;
        private final boolean effects;

        Removal(boolean dropsItem, boolean effects) {
            this.dropsItem = dropsItem;
            this.effects = effects;
        }
    }

    static final Duration LOAD_RETRY = Duration.ofSeconds(30);
    final Logger logger;
    final TaskScheduler scheduler;
    final FlagDatabase database;
    final FlagDesigns designs;
    final FlagItem flagItem;
    final int maxPerChunk;
    final FlagIndex index = new FlagIndex();
    final FlagSpawner spawner;
    volatile boolean loaded;

    final Messages messages;

    public FlagRegistry(
            Logger logger,
            TaskScheduler scheduler,
            FlagDatabase database,
            FlagDesigns designs,
            FlagItem flagItem,
            BedrockFlagModel bedrock,
            int maxPerChunk,
            int period,
            Messages messages) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.database = database;
        this.designs = designs;
        this.flagItem = flagItem;
        this.maxPerChunk = maxPerChunk;
        this.messages = messages;
        this.spawner = new FlagSpawner(
                logger, scheduler, this.index, designs, bedrock, period, id -> remove(id, Removal.DROP_SILENTLY));
    }

    // region Loading
    /** Loads all flags from the database and spawns those in loaded chunks. Retries while the database is down. */
    public void load() {
        this.database.loadAll().whenComplete((list, error) -> {
            if (error != null) {
                this.logger.warning("Flags could not be loaded, retrying in " + LOAD_RETRY.toSeconds() + " s.");
                this.scheduler.runAsyncLater(this::load, LOAD_RETRY);
                return;
            }
            list.forEach(this.index::add);
            this.loaded = true;
            this.logger.info("Loaded " + list.size() + " flags.");
            // No world wide iteration (Folia): every flag checks its own chunk on its region
            list.forEach(this.spawner::scheduleSpawn);
        });
    }

    public boolean isLoaded() {
        return this.loaded;
    }
    // endregion

    // region Queries
    public Optional<FlagData> atMast(Block block) {
        return this.index.atMast(block);
    }

    /** Flags that lose their hold when the block goes away. */
    public List<FlagData> dependingOn(Block block) {
        return this.index.dependingOn(block);
    }

    public Optional<FlagData> byHitbox(Entity entity) {
        return this.spawner.byHitbox(entity);
    }

    public List<FlagData> inWorld(String world) {
        return this.index.inWorld(world);
    }

    public Collection<FlagData> all() {
        return this.index.all();
    }

    public Optional<FlagDesign> design(FlagData data) {
        return this.designs.get(data.design());
    }

    /** A flag item with the data of a placed flag. */
    public ItemStack item(FlagData data) {
        return design(data)
                .map(design -> this.flagItem.create(design, data.scale(), data.scaleY(), 1))
                .orElseGet(() -> this.flagItem.createUnknown(data.design(), data.scale(), data.scaleY()));
    }
    // endregion

    // region Place and remove
    /**
     * Whether the cloth at rest only hangs in passable blocks (air, plants, torches ...). Mast blocks
     * count as free for flags on a mast: the cloth hangs right next to the thin mast, inside its
     * block. Blocks owned by another region (Folia, long flags) cannot be read and count as free.
     */
    static boolean hasRoom(World world, FlagData data, FlagDesign design) {
        for (FlagData.BlockKey key : data.clothBlocks(design.width(), design.height())) {
            Location location = new Location(world, key.x(), key.y(), key.z());
            if (!Bukkit.isOwnedByCurrentRegion(location)) continue;
            Block block = world.getBlockAt(key.x(), key.y(), key.z());
            if (block.isPassable()) continue;
            if (data.mount() == FlagMount.POST && FlagMasts.isMast(block.getType())) continue;
            return false;
        }
        return true;
    }

    /**
     * Places a flag on the given block (top of a mast or pillar, or the clicked wall block). One flag
     * per block, also for walls (a second face of the same block is {@link PlaceResult#OCCUPIED}).
     * Call on the region thread of the block.
     */
    public PlaceResult place(
            Player player, Block mast, FlagMount mount, FlagDesign design, FlagItem.Scale scale, float yaw) {
        if (!this.loaded) return PlaceResult.NOT_LOADED;
        FlagData data = new FlagData(
                UUID.randomUUID(),
                mast.getWorld().getName(),
                mast.getX(),
                mast.getY(),
                mast.getZ(),
                yaw,
                design.id(),
                scale.x(),
                scale.y(),
                mount,
                player.getUniqueId(),
                player.getName(),
                LocalDateTime.now());

        if (!hasRoom(mast.getWorld(), data, design)) return PlaceResult.BLOCKED;

        PlaceResult result = this.index.place(data, this.maxPerChunk);
        if (result != PlaceResult.PLACED) return result;
        this.spawner.spawn(data.id());

        this.database.create(data).whenComplete((ignored, error) -> {
            if (error == null) return;
            // Not saved: it would be gone after a restart. Take it down again and give the item back.
            if (!remove(data.id(), Removal.DROP_SILENTLY)) return;
            this.scheduler.runOn(player, () -> this.messages.send(player, "flag.save-failed"), null);
        });
        return PlaceResult.PLACED;
    }

    /**
     * Removes a flag: entities and database entry; {@code removal} decides about item and effects. Safe
     * to call from any thread and more than once; only the first call does anything.
     *
     * @return false if the flag was already removed
     */
    public boolean remove(UUID id, Removal removal) {
        FlagData data = this.index.forget(id);
        if (data == null) return false;
        this.database.delete(id);

        Location mast = data.mastLocation();
        if (mast == null) {
            // World not loaded: no entities to remove
            this.spawner.forget(id);
            return true;
        }
        runAtNow(mast, () -> {
            this.spawner.despawn(id);
            World world = mast.getWorld();
            Location center = center(world, data);
            if (removal.dropsItem) world.dropItemNaturally(center, item(data));
            if (removal.effects) {
                world.playSound(center, Sound.BLOCK_WOOL_BREAK, 1f, 1f);
                design(data)
                        .ifPresent(design -> world.spawnParticle(
                                Particle.BLOCK,
                                center,
                                30,
                                0.4,
                                0.4,
                                0.4,
                                design.particleMaterial().createBlockData()));
            }
        });
        return true;
    }

    /** {@code /worlds delete}: forgets all flags of the world, no item drops. */
    public void removeWorld(String world) {
        for (FlagData data : inWorld(world)) {
            if (this.index.forget(data.id()) == null) continue;
            this.spawner.forget(data.id());
        }
        this.database.deleteWorld(world).thenAccept(count -> {
            if (count > 0) this.logger.info("Deleted " + count + " flags of world " + world + ".");
        });
    }
    // endregion

    // region Chunks
    /** A chunk was loaded: spawn its flags (a tick later, not during the load itself). */
    public void onChunkLoad(Chunk chunk) {
        this.index.inChunk(chunk).forEach(this.spawner::scheduleSpawn);
    }

    /** A chunk was sent to a player: Bedrock players get to see the Bedrock models of its flags. */
    public void onPlayerChunkLoad(Player player, Chunk chunk) {
        this.spawner.onPlayerChunkLoad(player, chunk);
    }

    /** Removes all spawned models (plugin disable on Paper; on Folia they vanish with their chunks). */
    public void despawnAll() {
        this.spawner.despawnAll();
    }
    // endregion

    // region Helpers
    /** Middle of the cloth at rest. */
    Location center(World world, FlagData data) {
        int width = design(data).map(FlagDesign::width).orElse(5);
        int height = design(data).map(FlagDesign::height).orElse(3);
        double distance = data.offset() + width * data.scale() / 2;
        double base = data.baseAngle();
        return data.anchor(world)
                .add(Math.cos(base) * distance, -height * data.scaleY() / 2, -Math.sin(base) * distance);
    }

    void runAtNow(Location location, Runnable task) {
        if (Bukkit.isOwnedByCurrentRegion(location)) {
            task.run();
        } else {
            this.scheduler.runAt(location, task);
        }
    }
    // endregion
}
