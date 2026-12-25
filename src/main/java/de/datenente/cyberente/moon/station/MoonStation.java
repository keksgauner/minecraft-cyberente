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

import de.datenente.cyberente.moon.laser.MoonLasers;
import de.datenente.cyberente.moon.station.StationChunks.Placement;
import de.datenente.cyberente.moon.station.StationMarker.Entry;
import de.datenente.cyberente.moon.station.StationSite.ChunkPos;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.worlds.generators.MoonGenerator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Builds the space station once in every moon world, also in worlds from before 3.9.8: at the world spawn, or next to
 * it if players have built there (their blocks are never replaced). See {@link StationBlueprint} for the layout.
 *
 * <p>Order: snapshots of the chunks (region threads), survey and plan (async), marker (global region), blocks (region
 * threads), marker again. A restart in between continues with the marked site.
 */
public final class MoonStation implements Listener {

    /** The world and its spawn are ready by then. */
    private static final long START_DELAY_TICKS = 100L;

    /** UFOs land this far from the hub center: outside of the station and its flattened ground. */
    private static final int LANDING_DISTANCE = StationTerrain.REACH + 12;

    private final Logger logger;
    private final TaskScheduler scheduler;
    private final StationMarker marker;
    private final StationChunks chunks;
    private final MoonLasers lasers;

    public MoonStation(Plugin plugin, Logger logger, TaskScheduler scheduler, MoonLasers lasers) {
        this.lasers = lasers;
        this.logger = logger;
        this.scheduler = scheduler;
        this.marker = new StationMarker(plugin);
        this.chunks = new StationChunks(scheduler);
    }

    /**
     * A free place next to the station of a world, for UFOs; empty before the station is planned. On the global
     * region.
     */
    public Optional<Location> landingPlace(World world) {
        return this.marker.read(world).map(entry -> {
            StationSite site = entry.site();
            return new Location(world, site.x() + LANDING_DISTANCE + 0.5, entry.floor(), site.z() + 0.5);
        });
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        World world = event.getWorld();
        if (!(world.getGenerator() instanceof MoonGenerator)) return;
        this.scheduler.runGlobalLater(() -> start(world), START_DELAY_TICKS);
    }

    /** On the global region. */
    private void start(World world) {
        // Unloaded or deleted in the meantime
        if (Bukkit.getWorld(world.getUID()) == null) return;
        Entry entry = this.marker.read(world).orElse(null);
        if (entry != null && entry.done()) return;

        Map<BlockPos, BlockData> station;
        try {
            station = parse(StationBlueprint.create());
        } catch (IllegalArgumentException ex) {
            this.logger.log(Level.SEVERE, "The moon station has an invalid block, nothing was built", ex);
            return;
        }
        if (entry != null) {
            resume(world, station, entry);
            return;
        }
        Location spawn = world.getSpawnLocation();
        search(world, station, StationSite.candidates(spawn.getBlockX(), spawn.getBlockZ()), 0);
    }

    /** All block data at once, so an invalid block is found before anything changes. */
    private static Map<BlockPos, BlockData> parse(Map<BlockPos, String> blueprint) {
        Map<String, BlockData> parsed = new HashMap<>();
        Map<BlockPos, BlockData> station = new HashMap<>();
        blueprint.forEach((pos, block) -> station.put(pos, parsed.computeIfAbsent(block, Bukkit::createBlockData)));
        return station;
    }

    // region Site
    /** Takes the first site without player blocks, one after the other. */
    private void search(World world, Map<BlockPos, BlockData> station, List<StationSite> sites, int index) {
        if (index >= sites.size()) {
            this.logger.warning("No free place for the moon station in world " + world.getName()
                    + ": there are player-built blocks at the spawn and at all alternative sites");
            return;
        }
        StationSite site = sites.get(index);
        survey(world, site, survey -> {
            OptionalInt floor = survey.freeFloor();
            if (floor.isEmpty()) {
                search(world, station, sites, index + 1);
                return;
            }
            Entry entry = new Entry(site, floor.getAsInt(), false);
            Map<ChunkPos, List<Placement>> plan = plan(survey, station, entry);
            this.scheduler.runGlobal(() -> {
                this.marker.write(world, entry);
                build(world, plan, entry);
            });
        });
    }

    /** Goes on after a restart; the blocks there are the unfinished station, so they are not checked. */
    private void resume(World world, Map<BlockPos, BlockData> station, Entry entry) {
        survey(world, entry.site(), survey -> {
            Map<ChunkPos, List<Placement>> plan = plan(survey, station, entry);
            this.scheduler.runGlobal(() -> build(world, plan, entry));
        });
    }

    /** Hands the surveyed site to {@code next} on an async thread. */
    private void survey(World world, StationSite site, Consumer<StationSurvey> next) {
        int minHeight = world.getMinHeight();
        int maxHeight = world.getMaxHeight();
        this.chunks.snapshots(world, site.chunks()).whenComplete((snapshots, error) -> {
            if (error != null) {
                failed(world, error);
                return;
            }
            this.scheduler.runAsync(() -> {
                try {
                    next.accept(new StationSurvey(site, snapshots, minHeight, maxHeight));
                } catch (RuntimeException ex) {
                    failed(world, ex);
                }
            });
        });
    }
    // endregion

    // region Building
    /** Levelled ground with the station on top, sorted by chunk. */
    private static Map<ChunkPos, List<Placement>> plan(
            StationSurvey survey, Map<BlockPos, BlockData> station, Entry entry) {
        BlockData air = Material.AIR.createBlockData();
        BlockData ground = Material.END_STONE.createBlockData();
        Map<BlockPos, BlockData> blocks = new HashMap<>();
        survey.levelling(entry.floor())
                .forEach((pos, material) -> blocks.put(pos, material == Material.AIR ? air : ground));
        station.forEach((pos, data) -> blocks.put(survey.world(pos.x(), entry.floor() + pos.y(), pos.z()), data));

        Map<ChunkPos, List<Placement>> plan = new HashMap<>();
        blocks.forEach((pos, data) -> plan.computeIfAbsent(ChunkPos.of(pos), chunk -> new ArrayList<>())
                .add(new Placement(pos, data)));
        return plan;
    }

    private void build(World world, Map<ChunkPos, List<Placement>> plan, Entry entry) {
        this.logger.info("Building the moon station in world " + world.getName() + " at " + coordinates(entry));
        BlockPos chest = place(entry, StationBlueprint.STARTER_CHEST);
        BlockPos laser = place(entry, StationBlueprint.LASER);
        this.chunks
                .place(world, plan, chunk -> {
                    ChunkPos here = new ChunkPos(chunk.getX(), chunk.getZ());
                    if (ChunkPos.of(chest).equals(here)) fillChest(chunk, chest);
                    if (ChunkPos.of(laser).equals(here)) this.lasers.install(block(chunk, laser));
                })
                .whenComplete((ignored, error) -> {
                    if (error != null) failed(world, error);
                    else this.scheduler.runGlobal(() -> finish(world, entry));
                });
    }

    /** On the global region. */
    private void finish(World world, Entry entry) {
        StationSite site = entry.site();
        if (site.atSpawn()) {
            BlockPos spawn = StationBlueprint.SPAWN;
            world.setSpawnLocation(site.x() + spawn.x(), entry.floor() + spawn.y(), site.z() + spawn.z());
        }
        this.marker.write(world, entry.finished());
        this.logger.info("The moon station in world " + world.getName() + " is finished at " + coordinates(entry)
                + (site.atSpawn() ? "" : " (not at the spawn: players have built there)"));
    }

    private void failed(World world, Throwable error) {
        this.logger.log(
                Level.WARNING,
                "The moon station in world " + world.getName() + " could not be built, next try on the next start",
                error);
    }

    private static String coordinates(Entry entry) {
        return entry.site().x() + " " + (entry.floor() + 1) + " " + entry.site().z();
    }

    /** A place of the blueprint in the world. */
    private static BlockPos place(Entry entry, BlockPos pos) {
        return new BlockPos(
                entry.site().x() + pos.x(),
                entry.floor() + pos.y(),
                entry.site().z() + pos.z());
    }

    private static Block block(Chunk chunk, BlockPos pos) {
        return chunk.getBlock(pos.x() & 15, pos.y(), pos.z() & 15);
    }

    /** A modest start: there is no wood and no grass on the moon. */
    private static void fillChest(Chunk chunk, BlockPos pos) {
        if (!(block(chunk, pos).getState(false) instanceof Chest chest)) return;
        chest.getBlockInventory().clear();
        chest.getBlockInventory()
                .addItem(
                        ItemStack.of(Material.BREAD, 16),
                        ItemStack.of(Material.IRON_PICKAXE),
                        ItemStack.of(Material.TORCH, 32),
                        ItemStack.of(Material.OAK_LOG, 16),
                        ItemStack.of(Material.OAK_SAPLING, 8),
                        ItemStack.of(Material.DIRT, 16),
                        ItemStack.of(Material.WHEAT_SEEDS, 16),
                        ItemStack.of(Material.WHEAT, 8),
                        ItemStack.of(Material.BUCKET));
    }
    // endregion
}
