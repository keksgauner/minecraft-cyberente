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
package de.datenente.cyberente.commands.stats;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.PlayerLookup;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Base for {@code /seen}, {@code /playtime}, {@code /death}: {@code /<befehl> [spieler|top]}.
 *
 * <ul>
 *   <li>Without a name the command shows the sender's own values.
 *   <li>Other players and the top list need {@link #OTHERS_PERMISSION} (default: op).
 *   <li>The database is queried asynchronously (ADR-004), the answer is sent on the sender's
 *       thread (Folia).
 * </ul>
 */
abstract class PlayerStatsCommand extends Command implements TreeCommand {

    static final String OTHERS_PERMISSION = "cyberente.stats.others";
    static final String DATABASE_ERROR =
            "<red>Die Datenbank ist gerade nicht erreichbar, versuche es später noch einmal.</red>";
    static final int TOP_LIMIT = 10;

    final PlayerDatabase database;
    final TaskScheduler scheduler;

    PlayerStatsCommand(
            String name,
            String description,
            String usage,
            List<String> aliases,
            String permission,
            PlayerDatabase database,
            TaskScheduler scheduler) {
        super(name, description, usage, aliases);
        this.setPermission(permission);
        this.database = database;
        this.scheduler = scheduler;
    }

    /** Shows the values of one player. Runs on the sender's thread. */
    abstract void show(CommandSender sender, SQLPlayer player);

    /** Whether the command has a top list ({@code /<befehl> top}). */
    boolean hasTop() {
        return false;
    }

    /** Loads the top list; only called if {@link #hasTop()}. */
    CompletableFuture<List<SQLPlayer>> loadTop() {
        return CompletableFuture.failedFuture(new UnsupportedOperationException("no top list"));
    }

    /** Header and one line per entry of the top list. Runs on the sender's thread. */
    void showTop(CommandSender sender, List<SQLPlayer> players) {}

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length > 1) {
            Message.send(sender, "<red>Benutze {0}</red>", this.getUsage());
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("top") && hasTop()) {
            if (denyOthers(sender)) return true;
            loadTop()
                    .whenComplete((players, error) -> reply(sender, () -> {
                        if (error != null) {
                            Message.send(sender, DATABASE_ERROR);
                        } else if (players.isEmpty()) {
                            Message.send(sender, "<gray>Noch keine Einträge.</gray>");
                        } else {
                            showTop(sender, players);
                        }
                    }));
            return true;
        }

        String name;
        if (args.length == 1) {
            name = args[0];
        } else if (sender instanceof Player player) {
            name = player.getName();
        } else {
            Message.send(sender, "<red>Benutze {0}</red>", this.getUsage());
            return true;
        }
        if (!name.equalsIgnoreCase(sender.getName()) && denyOthers(sender)) return true;

        PlayerLookup.find(this.database, name)
                .whenComplete((found, error) -> reply(sender, () -> {
                    if (error != null) {
                        Message.send(sender, DATABASE_ERROR);
                        return;
                    }
                    Optional<SQLPlayer> player = found;
                    if (player.isEmpty()) {
                        Message.send(sender, "<red>{0} war noch nie auf dem Server.</red>", name);
                        return;
                    }
                    show(sender, player.get());
                }));
        return true;
    }

    static boolean denyOthers(CommandSender sender) {
        if (sender.hasPermission(OTHERS_PERMISSION)) return false;
        Message.send(sender, "<red>Du kannst nur deine eigenen Werte sehen.</red>");
        return true;
    }

    /** Runs {@code task} on the sender's thread: the player's entity scheduler or the global region. */
    void reply(CommandSender sender, Runnable task) {
        if (sender instanceof Player player) {
            this.scheduler.runOn(player, task, null);
        } else {
            this.scheduler.runGlobal(task);
        }
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (args.length != 1 || !this.testPermissionSilent(sender) || !sender.hasPermission(OTHERS_PERMISSION)) {
            return List.of();
        }
        // Online players only: tab completion runs synchronously, no database query here
        List<String> suggestions = new ArrayList<>();
        if (hasTop()) suggestions.add("top");
        Bukkit.getOnlinePlayers().forEach(player -> suggestions.add(player.getName()));
        return Message.filter(suggestions, args[0]);
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        // Other players and the top list need the extra permission, so only show them with it
        if (hasTop()) root.then(nodes.literal("top", OTHERS_PERMISSION));
        root.then(nodes.player("spieler")
                .requires(source -> source.getSender().hasPermission(OTHERS_PERMISSION)));
    }
}
