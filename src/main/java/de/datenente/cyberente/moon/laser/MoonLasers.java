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
package de.datenente.cyberente.moon.laser;

import de.datenente.cyberente.moon.MoonRules;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;

/**
 * The lasers in loaded chunks. A laser stands on 3x3 metal blocks like a beacon, sees the sky and shoots down meteoroids
 * in its range. The map is read from any thread, blocks and entities only on the laser's region.
 */
public final class MoonLasers {

    /** Protected area around a laser (blocks, horizontal). */
    public static final int RANGE = 64;

    /** The head needs this long to turn to its target. */
    private static final long AIM_TICKS = LaserHead.TURN_TICKS;

    private static final float SHOT_VOLUME = 4f;
    private static final float SHOT_PITCH = 1.8f;

    /** What a laser lacks, or nothing. */
    enum Status {
        READY,
        NO_MOON,
        NO_BASE,
        NO_SKY
    }

    private final Plugin plugin;
    private final TaskScheduler scheduler;
    private final LaserItem item;
    private final ResourcePackPlayers packPlayers;
    private final BedrockPlayers bedrockPlayers;

    private final Map<LaserPos, LaserHead> lasers = new ConcurrentHashMap<>();

    public MoonLasers(
            Plugin plugin,
            TaskScheduler scheduler,
            LaserItem item,
            ResourcePackPlayers packPlayers,
            BedrockPlayers bedrockPlayers) {
        this.plugin = plugin;
        this.scheduler = scheduler;
        this.item = item;
        this.packPlayers = packPlayers;
        this.bedrockPlayers = bedrockPlayers;
    }

    // region Blocks
    /** Makes a placed block a laser. */
    public void install(Block block) {
        this.item.mark(block);
        add(block);
    }

    void add(Block block) {
        LaserPos pos = LaserPos.of(block);
        LaserHead head = new LaserHead(pos.center(), this.plugin, this.packPlayers, this.bedrockPlayers);
        LaserHead old = this.lasers.put(pos, head);
        if (old != null) old.remove();
        this.scheduler.runOnTimer(
                head.anchor(),
                task -> {
                    // Broken or unloaded, or a new head took over
                    if (this.lasers.get(pos) == head && this.item.isLaser(block)) {
                        head.turn();
                        return;
                    }
                    task.cancel();
                    this.lasers.remove(pos, head);
                    head.remove();
                },
                null,
                LaserHead.TURN_TICKS,
                LaserHead.TURN_TICKS);
    }

    void remove(Block block) {
        LaserHead head = this.lasers.remove(LaserPos.of(block));
        if (head != null) head.remove();
    }

    /** The heads are not saved, they vanish with the chunk. */
    void unload(Chunk chunk) {
        this.lasers
                .keySet()
                .removeIf(pos -> pos.world().equals(chunk.getWorld().getUID())
                        && pos.x() >> 4 == chunk.getX()
                        && pos.z() >> 4 == chunk.getZ());
    }

    Status status(Block block) {
        World world = block.getWorld();
        if (!MoonRules.isMoon(world)) return Status.NO_MOON;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!Tag.BEACON_BASE_BLOCKS.isTagged(
                        block.getRelative(dx, -1, dz).getType())) return Status.NO_BASE;
            }
        }
        boolean sky = world.getHighestBlockYAt(block.getX(), block.getZ()) <= block.getY();
        return sky ? Status.READY : Status.NO_SKY;
    }
    // endregion

    // region Defense
    /** The closest laser with this place in its range; whether it works is only known on its region. */
    public Optional<LaserPos> near(Location place) {
        return this.lasers.keySet().stream()
                .filter(pos -> pos.world().equals(place.getWorld().getUID()))
                .filter(pos -> pos.horizontalDistanceSquared(place.getX(), place.getZ()) <= RANGE * RANGE)
                .min(Comparator.comparingDouble(pos -> pos.horizontalDistanceSquared(place.getX(), place.getZ())));
    }

    /** Tells {@code answer} on the laser's region whether the laser can shoot. */
    public void whenChecked(LaserPos laser, Consumer<Boolean> answer) {
        Location center = laser.center();
        this.scheduler.runAt(
                center,
                () -> answer.accept(this.lasers.containsKey(laser) && status(center.getBlock()) == Status.READY));
    }

    /** Aims and shoots; {@code hit} runs on the laser's region when the beam appears, not at all if it is broken. */
    public void shoot(LaserPos laser, Location target, Runnable hit) {
        whenChecked(laser, ready -> {
            LaserHead head = this.lasers.get(laser);
            if (!ready || head == null) return;
            head.aim(target);
            this.scheduler.runAtLater(
                    laser.center(),
                    () -> {
                        if (this.lasers.get(laser) != head) return;
                        Location muzzle = head.middle();
                        LaserBeam.show(muzzle, target, this.scheduler);
                        muzzle.getWorld()
                                .playSound(
                                        muzzle,
                                        Sound.ENTITY_WARDEN_SONIC_BOOM,
                                        SoundCategory.BLOCKS,
                                        SHOT_VOLUME,
                                        SHOT_PITCH);
                        hit.run();
                    },
                    AIM_TICKS);
        });
    }
    // endregion
}
