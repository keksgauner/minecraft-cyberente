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
package de.datenente.cyberente.moon;

import de.datenente.cyberente.moon.terrain.MoonGround;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Cows with helmets on the moon. Small herds appear on the moon's ground near players (not when chunks are generated,
 * so already explored areas get them too). Calves of moon cows get their helmet when they are grown up.
 */
public final class MoonCows implements Listener {

    static final long SPAWN_PERIOD_TICKS = 30 * 20L;

    /** One of this many attempts per player spawns a herd. */
    static final int SPAWN_CHANCE = 3;

    static final int MIN_HERD = 2;
    static final int MAX_HERD = 3;

    /** No new herd with this many moon cows within {@link #CROWD_RADIUS}. */
    static final int CROWD = 4;

    static final double CROWD_RADIUS = 48;
    static final double MIN_DISTANCE = 20;
    static final double MAX_DISTANCE = 36;

    /** Cows of a herd stand at most this far from its center. */
    static final int HERD_SPREAD = 3;

    /** Chunks around the player that must belong to the current region (Folia); covers {@link #CROWD_RADIUS}. */
    static final int REGION_CHUNKS = 4;

    final Plugin plugin;
    final TaskScheduler scheduler;
    final BedrockPlayers bedrockPlayers;

    /** Marks a moon cow in its PersistentDataContainer. */
    final NamespacedKey cowKey;

    public MoonCows(Plugin plugin, TaskScheduler scheduler, BedrockPlayers bedrockPlayers) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.bedrockPlayers = bedrockPlayers;
        this.cowKey = new NamespacedKey(plugin, "moon_cow");
    }

    public void start() {
        this.scheduler.runGlobalTimer(
                task -> {
                    for (Player player : Bukkit.getOnlinePlayers()) {
                        this.scheduler.runOn(player, () -> trySpawnNear(player), null);
                    }
                },
                SPAWN_PERIOD_TICKS,
                SPAWN_PERIOD_TICKS);
    }

    // region Spawning
    void trySpawnNear(Player player) {
        World world = player.getWorld();
        if (!MoonRules.isMoon(world) || !Boolean.TRUE.equals(world.getGameRuleValue(GameRules.SPAWN_MOBS))) return;
        ThreadLocalRandom random = ThreadLocalRandom.current();
        if (random.nextInt(SPAWN_CHANCE) != 0) return;
        Location center = player.getLocation();
        if (!Bukkit.isOwnedByCurrentRegion(center, REGION_CHUNKS)) return;
        if (world.getNearbyEntitiesByType(Cow.class, center, CROWD_RADIUS, this::isMoonCow)
                        .size()
                >= CROWD) return;

        double angle = random.nextDouble(2 * Math.PI);
        double distance = random.nextDouble(MIN_DISTANCE, MAX_DISTANCE);
        int x = (int) Math.floor(center.getX() + Math.cos(angle) * distance);
        int z = (int) Math.floor(center.getZ() + Math.sin(angle) * distance);
        int herd = random.nextInt(MIN_HERD, MAX_HERD + 1);
        for (int cow = 0; cow < herd; cow++) {
            spawnOnGround(
                    world,
                    x + random.nextInt(-HERD_SPREAD, HERD_SPREAD + 1),
                    z + random.nextInt(-HERD_SPREAD, HERD_SPREAD + 1));
        }
    }

    /** Only on natural moon ground, never on roofs or floors of buildings. */
    void spawnOnGround(World world, int x, int z) {
        if (!world.isChunkLoaded(x >> 4, z >> 4)) return;
        Block ground = world.getHighestBlockAt(x, z);
        if (!MoonGround.isSurface(ground.getType())) return;
        Cow spawned = world.spawn(ground.getLocation().add(0.5, 1, 0.5), Cow.class, this::mark);
        dress(spawned);
    }
    // endregion

    // region Helmets
    boolean isMoonCow(Cow cow) {
        return cow.getPersistentDataContainer().has(this.cowKey);
    }

    void mark(Cow cow) {
        cow.getPersistentDataContainer().set(this.cowKey, PersistentDataType.BOOLEAN, true);
    }

    /** Puts the helmet on, for a calf when it is grown up. On the cow's region. */
    void dress(Cow cow) {
        if (!cow.isValid() || CowHelmet.isWornBy(cow)) return;
        if (cow.isAdult()) {
            CowHelmet.putOn(cow, this.plugin, this.scheduler, this.bedrockPlayers);
            return;
        }
        // The age of a calf counts up to 0
        this.scheduler.runOnLater(cow, () -> dress(cow), null, 1L - cow.getAge());
    }

    /** Helmets are not saved: put them on again. */
    @EventHandler
    public void onLoad(EntitiesLoadEvent event) {
        for (Entity entity : event.getEntities()) {
            if (entity instanceof Cow cow && isMoonCow(cow)) this.scheduler.runOnLater(cow, () -> dress(cow), null, 1L);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (!(event.getEntity() instanceof Cow calf)) return;
        if (!(event.getMother() instanceof Cow mother) || !(event.getFather() instanceof Cow father)) return;
        if (!isMoonCow(mother) && !isMoonCow(father)) return;
        mark(calf);
        // The calf enters the world after this event
        this.scheduler.runOnLater(calf, () -> dress(calf), null, 1L);
    }
    // endregion
}
