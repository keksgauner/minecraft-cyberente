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
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.generator.ChunkGenerator;
import org.codehaus.plexus.util.FileUtils;
import org.jetbrains.annotations.Nullable;

/**
 * Creates, unloads and deletes worlds. All methods must be called from the global region (on
 * Paper: the main thread); only supported where {@code ServerPlatform#supportsWorldManagement()}.
 */
public class CustomWorldCreator {

    /** World names are used as folder names, so only allow a safe subset (no path traversal). */
    static final Pattern WORLD_NAME = Pattern.compile("[a-z0-9_\\-]{1,64}");

    /** Since 26.1 every world is a folder {@code dimensions/<namespace>/<key>} in the level directory. */
    static final String DIMENSIONS_FOLDER = "dimensions";

    /** Keys of the vanilla dimensions (namespace {@code minecraft}), never deleted. */
    static final Set<String> VANILLA_DIMENSIONS = Set.of("overworld", "the_nether", "the_end");

    /** Every world folder from before 26.1 has this file; since 26.1 only the level directory. */
    static final String LEVEL_DAT = "level.dat";

    public static boolean isValidWorldName(String worldName) {
        return worldName != null && WORLD_NAME.matcher(worldName).matches();
    }

    /** Creates or loads a world; without a generator with the vanilla terrain. */
    public static World createWorld(
            String worldName, World.Environment environment, @Nullable ChunkGenerator generator) {
        WorldCreator creator = new WorldCreator(worldName);

        creator.environment(environment);
        if (generator != null) {
            creator.generator(generator);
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
            String worldName,
            boolean save,
            TaskScheduler scheduler,
            WorldUnloader unloader,
            Consumer<Player> teleportFailed) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) return CompletableFuture.completedFuture(false);

        World fallback = Bukkit.getWorlds().getFirst();
        if (fallback.equals(world)) return CompletableFuture.completedFuture(false);
        Location spawn = fallback.getSpawnLocation();

        List<CompletableFuture<Void>> teleports = world.getPlayers().stream()
                .map(player -> player.teleportAsync(spawn).<Void>handle((success, error) -> {
                    if (error != null || !Boolean.TRUE.equals(success)) teleportFailed.accept(player);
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
            String worldName, TaskScheduler scheduler, WorldUnloader unloader, Consumer<Player> teleportFailed) {
        if (!isValidWorldName(worldName)) return CompletableFuture.completedFuture(false);
        if (isProtectedWorld(worldName)) return CompletableFuture.completedFuture(false);

        Path worldFolder = worldFolder(worldName);
        if (worldFolder == null) return CompletableFuture.completedFuture(false);
        Path levelDirectory = Bukkit.getServer().getLevelDirectory();
        Path container = Bukkit.getWorldContainer().toPath();
        boolean loaded = Bukkit.getWorld(worldName) != null;
        CompletableFuture<Boolean> unloaded = loaded
                ? unloadWorld(worldName, false, scheduler, unloader, teleportFailed)
                : CompletableFuture.completedFuture(true);

        return unloaded.thenCompose(ok -> {
            if (!ok) return CompletableFuture.completedFuture(false);
            CompletableFuture<Boolean> deleted = new CompletableFuture<>();
            scheduler.runAsync(() -> {
                try {
                    // Real paths: no symlink may lead out of the dimensions folder or the container
                    Path folder = worldFolder.toRealPath();
                    if (!isDeletableWorldFolder(folder, levelDirectory.toRealPath(), container.toRealPath())) {
                        deleted.complete(false);
                        return;
                    }
                    FileUtils.deleteDirectory(folder.toFile());
                    deleted.complete(true);
                } catch (IOException | RuntimeException ex) {
                    deleted.completeExceptionally(ex);
                }
            });
            return deleted;
        });
    }

    /**
     * The folder of a world: from the server while it is loaded, otherwise where Paper puts worlds
     * created by name ({@code dimensions/minecraft/<name>}), or the pre-26.1 folder next to the level
     * directory if it was never converted. Null if there is no such folder.
     */
    static @Nullable Path worldFolder(String worldName) {
        World world = Bukkit.getWorld(worldName);
        if (world != null) return world.getWorldPath();
        Path dimension = Bukkit.getServer()
                .getLevelDirectory()
                .resolve(DIMENSIONS_FOLDER)
                .resolve(NamespacedKey.MINECRAFT)
                .resolve(worldName);
        if (Files.isDirectory(dimension)) return dimension;
        Path legacy = Bukkit.getWorldContainer().toPath().resolve(worldName);
        if (Files.isRegularFile(legacy.resolve(LEVEL_DAT))) return legacy;
        return null;
    }

    /**
     * Whether a folder may be deleted as a world (all paths real, see {@link Path#toRealPath}): a
     * dimension {@code <level>/dimensions/<namespace>/<key>} except the vanilla ones, or a pre-26.1
     * world folder with {@code level.dat} directly in the container. The container is usually the
     * server root, so never e.g. "plugins", "logs" or "config".
     */
    static boolean isDeletableWorldFolder(Path folder, Path levelDirectory, Path container) {
        Path parent = folder.getParent();
        if (parent == null) return false;
        if (levelDirectory.resolve(DIMENSIONS_FOLDER).equals(parent.getParent())) {
            String namespace = parent.getFileName().toString();
            String key = folder.getFileName().toString();
            return !(namespace.equals(NamespacedKey.MINECRAFT) && VANILLA_DIMENSIONS.contains(key));
        }
        return parent.equals(container)
                && !folder.equals(levelDirectory)
                && Files.isRegularFile(folder.resolve(LEVEL_DAT));
    }

    /** The default world and its vanilla nether/end dimensions are never deleted. */
    static boolean isProtectedWorld(String worldName) {
        String defaultWorld = Bukkit.getWorlds().getFirst().getName();
        return worldName.equalsIgnoreCase(defaultWorld)
                || worldName.equalsIgnoreCase(defaultWorld + "_nether")
                || worldName.equalsIgnoreCase(defaultWorld + "_the_end");
    }
}
