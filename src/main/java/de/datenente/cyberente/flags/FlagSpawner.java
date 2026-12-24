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

import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;

/**
 * The spawned models of the placed flags. The entities are not persistent (ADR-013): they are spawned when their chunk
 * loads and disappear with it. A model is only touched on the region thread of its mast.
 */
final class FlagSpawner {

    static final long BEDROCK_DELAY_TICKS = 20L;

    final Logger logger;
    final TaskScheduler scheduler;
    final FlagIndex index;
    final FlagDesigns designs;
    final BedrockFlagModel bedrock;
    final int period;

    /** Called with the flag's id if its mast is gone. */
    final Consumer<UUID> onMastLost;

    final Map<UUID, FlagModel> spawned = new ConcurrentHashMap<>();
    /** Hitbox entity → flag. */
    final Map<UUID, UUID> byHitbox = new ConcurrentHashMap<>();

    final Set<String> warnedDesigns = ConcurrentHashMap.newKeySet();

    FlagSpawner(
            Logger logger,
            TaskScheduler scheduler,
            FlagIndex index,
            FlagDesigns designs,
            BedrockFlagModel bedrock,
            int period,
            Consumer<UUID> onMastLost) {
        this.logger = logger;
        this.scheduler = scheduler;
        this.index = index;
        this.designs = designs;
        this.bedrock = bedrock;
        this.period = period;
        this.onMastLost = onMastLost;
    }

    Optional<FlagData> byHitbox(Entity entity) {
        if (!(entity instanceof Interaction)) return Optional.empty();
        UUID id = this.byHitbox.get(entity.getUniqueId());
        return id == null ? Optional.empty() : Optional.ofNullable(this.index.get(id));
    }

    /** Forgets the model without touching its entities (the world is not loaded or about to be deleted). */
    void forget(UUID id) {
        FlagModel model = this.spawned.remove(id);
        if (model != null) model.hitboxes.forEach(hitbox -> this.byHitbox.remove(hitbox.getUniqueId()));
    }

    /**
     * A chunk was sent to a player: Bedrock players get to see the Bedrock models of its flags.
     * Models spawned after this (a tick after the chunk load) are shown by {@link #showBedrock}.
     */
    void onPlayerChunkLoad(Player player, Chunk chunk) {
        if (!this.bedrock.isBedrock(player)) return;
        World world = chunk.getWorld();
        for (FlagData data : this.index.inChunk(chunk)) {
            this.scheduler.runAt(new Location(world, data.x(), data.y(), data.z()), () -> {
                FlagModel model = this.spawned.get(data.id());
                if (model != null && model.bedrockStand != null) this.bedrock.show(player, model.bedrockStand);
            });
        }
    }

    /** Removes all spawned models (plugin disable on Paper; on Folia they vanish with their chunks). */
    void despawnAll() {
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
        FlagData data = this.index.get(id);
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
            this.onMastLost.accept(id);
            return;
        }
        Optional<FlagDesign> design = this.designs.get(data.design());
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
}
