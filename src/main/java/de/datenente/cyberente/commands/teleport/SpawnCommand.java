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
package de.datenente.cyberente.commands.teleport;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /spawn}: teleports to the spawn of the main world (the first world of the server, its world spawn set with
 * {@code /setspawn} or vanilla {@code /setworldspawn}) after a countdown ({@link TeleportWarmup},
 * {@code teleport.spawnWarmupSeconds}); players with {@link #NO_WARMUP_PERMISSION} (OPs) go at once.
 */
public class SpawnCommand extends Command {

    public static final String PERMISSION = "cyberente.spawn";
    public static final String NO_WARMUP_PERMISSION = "cyberente.spawn.nowarmup";

    static final double BLOCK_CENTER = 0.5;

    final TaskScheduler scheduler;
    final Messages messages;
    final TeleportWarmup warmup;
    final int warmupSeconds;

    public SpawnCommand(TaskScheduler scheduler, Messages messages, TeleportWarmup warmup, int warmupSeconds) {
        super("spawn", messages.raw("command.spawn.description"), messages.raw("command.spawn.usage"), List.of());
        this.setPermission(PERMISSION);
        this.scheduler = scheduler;
        this.messages = messages;
        this.warmup = warmup;
        this.warmupSeconds = warmupSeconds;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        int seconds = player.hasPermission(NO_WARMUP_PERMISSION) ? 0 : this.warmupSeconds;
        this.warmup.start(player, seconds, null, this::teleport);
        return true;
    }

    /** Teleports to the spawn of the main world; on the player's thread. */
    void teleport(Player player) {
        // Folia: the world spawn is world data, read it on the global region
        this.scheduler.runGlobal(() -> {
            World world = Bukkit.getWorlds().getFirst();
            Location spawn = world.getSpawnLocation();
            // Middle of the spawn block, view direction as set
            spawn.set(spawn.getBlockX() + BLOCK_CENTER, spawn.getY(), spawn.getBlockZ() + BLOCK_CENTER);
            this.scheduler.runOn(
                    player,
                    () -> player.teleportAsync(spawn, PlayerTeleportEvent.TeleportCause.PLUGIN)
                            .thenAccept(success -> {
                                if (success) {
                                    this.scheduler.runOn(
                                            player, () -> this.messages.send(player, "spawn.teleported"), null);
                                }
                            }),
                    null);
        });
    }
}
