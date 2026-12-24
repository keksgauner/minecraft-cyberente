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
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * All placed flags: an in-memory copy of the database (loaded once at startup) and the spawned
 * models.
 *
 * <p>The flag data lives in the database, the entities are not persistent (ADR-013): they are
 * spawned when their chunk loads and disappear with it. The maps are concurrent (Folia: flags
 * tick on different region threads); a model is only touched on the region thread of its mast.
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
    static final long BEDROCK_DELAY_TICKS = 20L;

    final Logger logger;
    final TaskScheduler scheduler;
    final FlagDatabase database;
    final FlagDesigns designs;
    final FlagItem flagItem;
    final BedrockFlagModel bedrock;
    final int maxPerChunk;
    final int period;

    final Map<UUID, FlagData> flags = new ConcurrentHashMap<>();
    final Map<FlagData.BlockKey, UUID> byMast = new ConcurrentHashMap<>();
    final Map<FlagData.ChunkKey, Set<UUID>> byChunk = new ConcurrentHashMap<>();
    final Map<UUID, FlagModel> spawned = new ConcurrentHashMap<>();
    /** Hitbox entity → flag. */
    final Map<UUID, UUID> byHitbox = new ConcurrentHashMap<>();

    final Set<String> warnedDesigns = ConcurrentHashMap.newKeySet();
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
        this.bedrock = bedrock;
        this.maxPerChunk = maxPerChunk;
        this.period = period;
        this.messages = messages;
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
            for (FlagData data : list) index(data);
            this.loaded = true;
            this.logger.info("Loaded " + list.size() + " flags.");
            // No world wide iteration (Folia): every flag checks its own chunk on its region
            for (FlagData data : list) scheduleSpawn(data);
        });
    }

    public boolean isLoaded() {
        return this.loaded;
    }
    // endregion

    // region Queries
    public Optional<FlagData> atMast(Block block) {
        UUID id = this.byMast.get(FlagData.BlockKey.of(block));
        return id == null ? Optional.empty() : Optional.ofNullable(this.flags.get(id));
    }

    /**
     * Flags that lose their hold when the block goes away: the flag on the block itself, and pillar
     * flags up to {@link FlagMasts#MIN_HEIGHT} − 1 blocks above it (the column would be too short).
     */
    public List<FlagData> dependingOn(Block block) {
        List<FlagData> result = new ArrayList<>(1);
        atMast(block).ifPresent(result::add);
        for (int i = 1; i < FlagMasts.MIN_HEIGHT; i++) {
            atMast(block.getRelative(BlockFace.UP, i))
                    .filter(flag -> flag.mount() == FlagMount.PILLAR)
                    .ifPresent(result::add);
        }
        return result;
    }

    public Optional<FlagData> byHitbox(Entity entity) {
        if (!(entity instanceof Interaction)) return Optional.empty();
        UUID id = this.byHitbox.get(entity.getUniqueId());
        return id == null ? Optional.empty() : Optional.ofNullable(this.flags.get(id));
    }

    public List<FlagData> inWorld(String world) {
        return this.flags.values().stream()
                .filter(data -> data.world().equals(world))
                .toList();
    }

    public Collection<FlagData> all() {
        return List.copyOf(this.flags.values());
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

        synchronized (this) {
            if (this.byMast.containsKey(data.mast())) return PlaceResult.OCCUPIED;
            if (this.byChunk.getOrDefault(data.chunk(), Set.of()).size() >= this.maxPerChunk) {
                return PlaceResult.CHUNK_FULL;
            }
            index(data);
        }
        spawn(data.id());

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
        FlagData data = forget(id);
        if (data == null) return false;
        this.database.delete(id);

        Location mast = data.mastLocation();
        if (mast == null) {
            // World not loaded: no entities to remove
            FlagModel model = this.spawned.remove(id);
            if (model != null) model.hitboxes.forEach(hitbox -> this.byHitbox.remove(hitbox.getUniqueId()));
            return true;
        }
        runAtNow(mast, () -> {
            despawn(id);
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
            if (forget(data.id()) == null) continue;
            FlagModel model = this.spawned.remove(data.id());
            if (model != null) model.hitboxes.forEach(hitbox -> this.byHitbox.remove(hitbox.getUniqueId()));
        }
        this.database.deleteWorld(world).thenAccept(count -> {
            if (count > 0) this.logger.info("Deleted " + count + " flags of world " + world + ".");
        });
    }
    // endregion

    // region Spawning
    /** A chunk was loaded: spawn its flags (a tick later, not during the load itself). */
    public void onChunkLoad(Chunk chunk) {
        Set<UUID> ids = this.byChunk.get(new FlagData.ChunkKey(chunk.getWorld().getName(), chunk.getX(), chunk.getZ()));
        if (ids == null) return;
        for (UUID id : Set.copyOf(ids)) {
            FlagData data = this.flags.get(id);
            if (data != null) scheduleSpawn(data);
        }
    }

    /**
     * A chunk was sent to a player: Bedrock players get to see the Bedrock models of its flags.
     * Models spawned after this (a tick after the chunk load) are shown by {@link #showBedrock}.
     */
    public void onPlayerChunkLoad(Player player, Chunk chunk) {
        if (!this.bedrock.isBedrock(player)) return;
        Set<UUID> ids = this.byChunk.get(new FlagData.ChunkKey(chunk.getWorld().getName(), chunk.getX(), chunk.getZ()));
        if (ids == null) return;
        World world = chunk.getWorld();
        for (UUID id : Set.copyOf(ids)) {
            FlagData data = this.flags.get(id);
            if (data == null) continue;
            this.scheduler.runAt(new Location(world, data.x(), data.y(), data.z()), () -> {
                FlagModel model = this.spawned.get(id);
                if (model != null && model.bedrockStand != null) this.bedrock.show(player, model.bedrockStand);
            });
        }
    }

    /** Removes all spawned models (plugin disable on Paper; on Folia they vanish with their chunks). */
    public void despawnAll() {
        for (FlagModel model : List.copyOf(this.spawned.values())) model.remove();
        this.spawned.clear();
        this.byHitbox.clear();
    }

    void scheduleSpawn(FlagData data) {
        Location mast = data.mastLocation();
        if (mast == null) return; // world not loaded (yet): its ChunkLoadEvents spawn the flag later
        this.scheduler.runAt(mast, () -> spawn(data.id()));
    }

    /** Spawns the model if the chunk is loaded and it is not spawned yet. On the region thread of the mast. */
    void spawn(UUID id) {
        FlagData data = this.flags.get(id);
        if (data == null) return;
        World world = Bukkit.getWorld(data.world());
        if (world == null || !world.isChunkLoaded(data.x() >> 4, data.z() >> 4)) return;

        FlagModel existing = this.spawned.get(id);
        if (existing != null) {
            if (existing.isValid()) return;
            despawn(id);
        }

        Block mast = world.getBlockAt(data.x(), data.y(), data.z());
        if (!FlagMasts.isValid(mast, data.mount())) {
            this.logger.info("Flag " + id + " at " + data.mast() + " has no mast anymore, removing it.");
            remove(id, Removal.DROP_SILENTLY);
            return;
        }
        Optional<FlagDesign> design = design(data);
        if (design.isEmpty()) {
            if (this.warnedDesigns.add(data.design())) {
                this.logger.warning("Flag design '" + data.design()
                        + "' is unknown: flags with it are not shown, but stay in the database.");
            }
            return;
        }

        BedrockFlagModel bedrockModel = this.designs.inResourcePack(design.get().id()) ? this.bedrock : null;
        FlagModel model = FlagModel.spawn(world, data, design.get(), this.period, bedrockModel);
        this.spawned.put(id, model);
        model.hitboxes.forEach(hitbox -> this.byHitbox.put(hitbox.getUniqueId(), id));

        BlockDisplay anchor = model.anchor();
        this.scheduler.runOnTimer(
                anchor, handle -> animate(handle, model), () -> retired(id, model), this.period, this.period);
        this.scheduler.runOnLater(anchor, () -> showBedrock(model), null, BEDROCK_DELAY_TICKS);
    }

    void animate(TaskHandle handle, FlagModel model) {
        if (this.spawned.get(model.data.id()) != model || !model.isValid()) {
            handle.cancel();
            return;
        }
        BlockDisplay anchor = model.anchor();
        // Nobody looks: costs nothing
        if (anchor.getTrackedBy().isEmpty()) return;
        World world = anchor.getWorld();
        model.animate(this.period, WaveAnimation.wind(world.hasStorm(), world.isThundering()));
    }

    /** The anchor was removed (chunk unload, killed …): forget the model, it is respawned on the next chunk load. */
    void retired(UUID id, FlagModel model) {
        if (!this.spawned.remove(id, model)) return;
        model.hitboxes.forEach(hitbox -> this.byHitbox.remove(hitbox.getUniqueId()));
        try {
            model.remove();
        } catch (RuntimeException ex) {
            // Folia: the rest may belong to another thread by now; it is not persistent anyway
            this.logger.log(Level.FINE, "Could not remove the rest of flag " + id, ex);
        }
    }

    void despawn(UUID id) {
        FlagModel model = this.spawned.remove(id);
        if (model == null) return;
        model.hitboxes.forEach(hitbox -> this.byHitbox.remove(hitbox.getUniqueId()));
        model.remove();
    }

    /**
     * Shows a freshly spawned Bedrock model to the Bedrock players in its world. The stand is hidden
     * by default, so it is tracked by nobody yet: all players of the world are candidates.
     */
    void showBedrock(FlagModel model) {
        ArmorStand stand = model.bedrockStand;
        if (stand == null || this.spawned.get(model.data.id()) != model) return;
        for (Player player : Bukkit.getOnlinePlayers()) this.bedrock.show(player, stand);
    }
    // endregion

    // region Helpers
    void index(FlagData data) {
        this.flags.put(data.id(), data);
        this.byMast.put(data.mast(), data.id());
        this.byChunk
                .computeIfAbsent(data.chunk(), key -> ConcurrentHashMap.newKeySet())
                .add(data.id());
    }

    /** Removes the flag from all maps. Returns null if it was not (or no longer) there. */
    FlagData forget(UUID id) {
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
