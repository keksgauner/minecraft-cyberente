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

import de.datenente.cyberente.commands.Replies;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * {@code /tp} for OPs, across worlds and Folia regions ({@code teleportAsync}), see {@link TeleportArguments}. Replaces
 * the vanilla {@code /tp}; selectors and relative coordinates go to {@code minecraft:tp}, so nothing of vanilla is
 * lost ({@code /teleport} stays vanilla). The cause is {@code COMMAND}, so the cheat block applies as before.
 */
public class TeleportCommand extends Command {

    static final String VANILLA = "minecraft:tp ";

    final TaskScheduler scheduler;
    final Messages messages;

    public TeleportCommand(TaskScheduler scheduler, Messages messages) {
        super("tp", messages.raw("command.tp.description"), messages.raw("command.tp.usage"), List.of());
        this.setPermission("cyberente.tp");
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length > 0 && TeleportArguments.vanilla(args)) {
            Bukkit.dispatchCommand(sender, VANILLA + String.join(" ", args));
            return true;
        }
        Optional<TeleportArguments> parsed = TeleportArguments.parse(args);
        if (parsed.isEmpty()) {
            this.messages.send(sender, "tp.usage", this.getUsage());
            return true;
        }
        TeleportArguments arguments = parsed.get();

        Optional<Player> mover = mover(sender, arguments.player());
        if (mover.isEmpty()) return true;
        if (arguments.target() != null) {
            toPlayer(sender, mover.get(), arguments.target());
        } else {
            toPosition(sender, mover.get(), arguments);
        }
        return true;
    }

    /** The named player, or the sender without a name; empty (with a message) if there is none. */
    Optional<Player> mover(CommandSender sender, @Nullable String name) {
        if (name != null) {
            Player named = Bukkit.getPlayerExact(name);
            if (named == null) this.messages.send(sender, "common.player-offline", name);
            return Optional.ofNullable(named);
        }
        if (sender instanceof Player player) return Optional.of(player);
        this.messages.send(sender, "tp.usage", this.getUsage());
        return Optional.empty();
    }

    void toPlayer(CommandSender sender, Player mover, String targetName) {
        Player target = Bukkit.getPlayerExact(targetName);
        if (target == null) {
            this.messages.send(sender, "common.player-offline", targetName);
            return;
        }
        if (target.equals(mover)) {
            this.messages.send(sender, "tp.same-player");
            return;
        }
        // Folia: the target's position belongs to its region
        this.scheduler.runOn(
                target,
                () -> teleport(sender, mover, target.getLocation(), target.getName()),
                () -> Replies.send(this.scheduler, this.messages, sender, "common.player-left", targetName));
    }

    void toPosition(CommandSender sender, Player mover, TeleportArguments arguments) {
        double[] xyz = arguments.coordinates();
        String worldName = arguments.world();
        World named = worldName == null ? null : Bukkit.getWorld(worldName);
        if (worldName != null && named == null) {
            this.messages.send(sender, "tp.unknown-world", worldName);
            return;
        }
        this.scheduler.runOn(
                mover,
                () -> {
                    Location here = mover.getLocation();
                    World world = named == null ? here.getWorld() : named;
                    Location destination = new Location(world, xyz[0], xyz[1], xyz[2], here.getYaw(), here.getPitch());
                    teleport(sender, mover, destination, describe(world, xyz));
                },
                () -> Replies.send(this.scheduler, this.messages, sender, "common.player-left", mover.getName()));
    }

    String describe(World world, double[] xyz) {
        return this.messages
                .raw("tp.position")
                .replace("{0}", world.getName())
                .replace("{1}", format(xyz[0]))
                .replace("{2}", format(xyz[1]))
                .replace("{3}", format(xyz[2]));
    }

    /** Teleports {@code mover} on its own thread; {@code destination} is a copy, safe to hand over. */
    void teleport(CommandSender sender, Player mover, Location destination, String description) {
        this.scheduler.runOn(
                mover,
                () -> mover.teleportAsync(destination, PlayerTeleportEvent.TeleportCause.COMMAND)
                        .thenAccept(success -> {
                            if (!success) {
                                Replies.send(this.scheduler, this.messages, sender, "tp.failed", mover.getName());
                                return;
                            }
                            Replies.send(this.scheduler, this.messages, mover, "tp.done-self", description);
                            if (!mover.equals(sender)) {
                                Replies.send(
                                        this.scheduler,
                                        this.messages,
                                        sender,
                                        "tp.done-other",
                                        mover.getName(),
                                        description);
                            }
                        }),
                () -> Replies.send(this.scheduler, this.messages, sender, "common.player-left", mover.getName()));
    }

    static String format(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args) {
        String typed = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        List<String> suggestions = new ArrayList<>();
        int position = Math.max(0, args.length - 1);
        if (position <= 1) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (sender instanceof Player player && !player.canSee(online)) continue;
                suggestions.add(online.getName());
            }
        }
        if (position >= 3) {
            for (World world : Bukkit.getWorlds()) suggestions.add(world.getName());
        }
        return suggestions.stream()
                .filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(typed))
                .toList();
    }
}
