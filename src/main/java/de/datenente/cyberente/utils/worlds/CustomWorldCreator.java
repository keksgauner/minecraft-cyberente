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
package de.datenente.cyberente.utils.worlds;

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.codehaus.plexus.util.FileUtils;

/**
 * Creates, unloads and deletes worlds. All methods must be called from the global region (on
 * Paper: the main thread); only supported where {@code ServerPlatform#supportsWorldManagement()}.
 */
public class CustomWorldCreator {

    /** World names are used as folder names, so only allow a safe subset (no path traversal). */
    static final Pattern WORLD_NAME = Pattern.compile("[a-z0-9_\\-]{1,64}");

    public static boolean isValidWorldName(String worldName) {
        return worldName != null && WORLD_NAME.matcher(worldName).matches();
    }

    public static World createWorld(String worldName, World.Environment environment, CustomGenerator generator) {
        WorldCreator creator = new WorldCreator(worldName);

        creator.environment(environment);
        if (generator != null) {
            creator.generator(generator.getChunkGenerator());
        }

        return creator.createWorld();
    }

    /**
     * Teleports all players out of the world (non-blocking) and unloads it on the global region
     * once every teleport has finished, using the platform's {@link WorldUnloader} (Paper: Bukkit,
     * Canvas: {@code unloadWorldAsync}).
     *
     * @return completes with {@code true} if the world was unloaded, {@code false} if it is not
     *     loaded, is the default world or could not be unloaded
     */
    public static CompletableFuture<Boolean> unloadWorld(
            String worldName, boolean save, TaskScheduler scheduler, WorldUnloader unloader) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) return CompletableFuture.completedFuture(false);

        World fallback = Bukkit.getWorlds().getFirst();
        if (fallback.equals(world)) return CompletableFuture.completedFuture(false);
        Location spawn = fallback.getSpawnLocation();

        List<CompletableFuture<Void>> teleports = world.getPlayers().stream()
                .map(player -> player.teleportAsync(spawn).<Void>handle((success, error) -> {
                    if (error != null || !Boolean.TRUE.equals(success)) notifyTeleportFailed(player, scheduler);
                    return null;
                }))
                .toList();

        CompletableFuture<Boolean> result = new CompletableFuture<>();
        CompletableFuture.allOf(teleports.toArray(CompletableFuture[]::new))
                .whenComplete((ignored, error) ->
                        scheduler.runGlobal(() -> unloader.unload(world, save).whenComplete((unloaded, unloadError) -> {
                            if (unloadError != null) result.completeExceptionally(unloadError);
                            else result.complete(unloaded);
                        })));
        return result;
    }

    /**
     * Unloads the world (if loaded) without saving and deletes its folder asynchronously.
     *
     * @return completes with {@code true} if the folder was deleted
     */
    public static CompletableFuture<Boolean> deleteWorld(
            String worldName, TaskScheduler scheduler, WorldUnloader unloader) {
        if (!isValidWorldName(worldName)) return CompletableFuture.completedFuture(false);
        if (isProtectedWorld(worldName)) return CompletableFuture.completedFuture(false);

        File container = Bukkit.getWorldContainer();
        File worldFolder = new File(container, worldName);
        // The world container is usually the server root: only delete folders that really are worlds,
        // never e.g. "plugins", "logs" or "config"
        if (!isWorldFolder(worldFolder)) return CompletableFuture.completedFuture(false);
        boolean loaded = Bukkit.getWorld(worldName) != null;
        CompletableFuture<Boolean> unloaded =
                loaded ? unloadWorld(worldName, false, scheduler, unloader) : CompletableFuture.completedFuture(true);

        return unloaded.thenCompose(ok -> {
            if (!ok) return CompletableFuture.completedFuture(false);
            CompletableFuture<Boolean> deleted = new CompletableFuture<>();
            scheduler.runAsync(() -> {
                try {
                    if (!worldFolder.getCanonicalFile().getParentFile().equals(container.getCanonicalFile())) {
                        deleted.complete(false);
                        return;
                    }
                    FileUtils.deleteDirectory(worldFolder);
                    deleted.complete(true);
                } catch (IOException | RuntimeException ex) {
                    deleted.completeExceptionally(ex);
                }
            });
            return deleted;
        });
    }

    /** A world folder always contains a {@code level.dat}. */
    static boolean isWorldFolder(File folder) {
        return new File(folder, "level.dat").isFile();
    }

    /** The default world and its vanilla nether/end dimensions are never deleted. */
    static boolean isProtectedWorld(String worldName) {
        String defaultWorld = Bukkit.getWorlds().getFirst().getName();
        return worldName.equalsIgnoreCase(defaultWorld)
                || worldName.equalsIgnoreCase(defaultWorld + "_nether")
                || worldName.equalsIgnoreCase(defaultWorld + "_the_end");
    }

    static void notifyTeleportFailed(Player player, TaskScheduler scheduler) {
        scheduler.runOn(
                player, () -> Message.send(player, "<red>An error occurred while trying to teleport!</red>"), null);
    }
}
