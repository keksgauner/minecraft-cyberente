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
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.special.AFKDetector;
import de.datenente.cyberente.special.DayNight;
import de.datenente.cyberente.utils.PlayerLookup;
import de.datenente.cyberente.utils.TimeFormat;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/** {@code /info}: server info; {@code /info <spieler>}: player info (others need stats.others). */
public class InfoCommand extends Command implements TreeCommand {

    static final String LOCATION_PERMISSION = "cyberente.info.location";

    /** What is read from an online player on its own thread (Folia). */
    record OnlineState(String world, int ping, @Nullable Location location, boolean bedrock, boolean afk) {}

    /** All values of one player, collected before the answer. */
    record PlayerInfo(SQLPlayer player, int homes, @Nullable OnlineState online) {}

    final Plugin plugin;
    final Databases databases;
    final TaskScheduler scheduler;
    final ServerPlatform platform;
    final AFKDetector afkDetector;
    final BedrockPlayers bedrockPlayers;

    final Messages messages;

    public InfoCommand(
            Plugin plugin,
            Databases databases,
            TaskScheduler scheduler,
            ServerPlatform platform,
            AFKDetector afkDetector,
            BedrockPlayers bedrockPlayers, Messages messages) {
        super(
                "info",
                messages.raw("command.info.description"),
                messages.raw("command.info.usage"), List.of());
        this.setPermission("cyberente.info");
        this.plugin = plugin;
        this.databases = databases;
        this.scheduler = scheduler;
        this.platform = platform;
        this.afkDetector = afkDetector;
        this.bedrockPlayers = bedrockPlayers;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length == 0) {
            serverInfo(sender);
        } else if (args.length == 1) {
            if (!args[0].equalsIgnoreCase(sender.getName()) && PlayerStatsCommand.denyOthers(sender, this.messages)) return true;
            playerInfo(sender, args[0]);
        } else {
            this.messages.send(sender, "info.usage");
        }
        return true;
    }

    // region Server
    void serverInfo(CommandSender sender) {
        // Read on the sender's thread now, the player count comes from the database
        String tps = tps(sender);
        int online = Bukkit.getOnlinePlayers().size();
        int worlds = Bukkit.getWorlds().size();
        String clock = DayNight.clock(Bukkit.getWorlds().getFirst().getTime());

        this.databases
                .getPlayerDatabase()
                .countPlayers()
                .whenComplete((known, error) -> reply(sender, () -> {
                    this.messages.send(
                            sender,
                            "info.server",
                            this.plugin.getPluginMeta().getVersion(),
                            this.platform.getName());
                    this.messages.send(
                            sender,
                            "info.players",
                            online,
                            error == null ? known : "?");
                    this.messages.send(
                            sender,
                            "info.server-state",
                            tps,
                            worlds,
                            clock);
                }));
    }

    /** Paper: server TPS. Folia: TPS of the sender's region (there is no global TPS). */
    String tps(CommandSender sender) {
        double[] tps;
        if (!this.platform.isFolia()) {
            tps = Bukkit.getTPS();
        } else if (sender instanceof Player player) {
            tps = Bukkit.getRegionTPS(player.getLocation());
        } else {
            return "\u2013";
        }
        return tps == null || tps.length == 0
                ? "\u2013"
                : String.format(Locale.GERMANY, "%.1f", Math.min(20.0, tps[0]));
    }
    // endregion

    // region Player
    void playerInfo(CommandSender sender, String name) {
        PlayerLookup.find(this.databases.getPlayerDatabase(), name)
                .thenCompose(found -> {
                    if (found.isEmpty()) return CompletableFuture.completedFuture((PlayerInfo) null);
                    SQLPlayer player = found.get();
                    UUID uuid = UUID.fromString(player.getUuid());
                    return this.databases
                            .getHomeDatabase()
                            .getHomes(uuid)
                            .thenCompose(homes -> onlineState(uuid)
                                    .thenApply(online -> new PlayerInfo(player, homes.size(), online)));
                })
                .whenComplete((info, error) -> reply(sender, () -> {
                    if (error != null) {
                        this.messages.send(sender, "common.database-unavailable");
                    } else if (info == null) {
                        this.messages.send(sender, "stats.never-joined", name);
                    } else {
                        showPlayer(sender, info);
                    }
                }));
    }

    /** Reads world, ping, location … of an online player on its own thread; null if offline. */
    CompletableFuture<@Nullable OnlineState> onlineState(UUID uuid) {
        Player target = Bukkit.getPlayer(uuid);
        if (target == null) return CompletableFuture.completedFuture(null);
        CompletableFuture<@Nullable OnlineState> state = new CompletableFuture<>();
        var handle = this.scheduler.runOn(
                target,
                () -> state.complete(new OnlineState(
                        target.getWorld().getName(),
                        target.getPing(),
                        target.getLocation(),
                        this.bedrockPlayers.isBedrock(target),
                        this.afkDetector.status(uuid))),
                () -> state.complete(null));
        if (handle == null) state.complete(null);
        return state;
    }

    void showPlayer(CommandSender sender, PlayerInfo info) {
        SQLPlayer player = info.player();
        Instant now = Instant.now();
        OnlineState online = info.online();

        this.messages.send(
                sender,
                "info.player-header",
                player.getName(),
                online == null ? this.messages.text("info.offline") : this.messages.text("info.online"));
        this.messages.send(sender, "info.first-join", TimeFormat.date(player.getFirstJoin()));
        if (online != null) {
            Instant join = player.getLastJoin();
            this.messages.send(
                    sender,
                    "info.online-since",
                    join == null ? "?" : TimeFormat.duration(Duration.between(join, now)));
        } else if (player.getLastLeave() != null) {
            this.messages.send(
                    sender,
                    "info.last-online",
                    TimeFormat.agoWithDate(player.getLastLeave(), now));
        }
        this.messages.send(
                sender,
                "info.stats",
                TimeFormat.minutes(player.getPlaytime()),
                player.getDeaths(),
                info.homes());

        if (online == null) return;
        List<Component> details = new ArrayList<>();
        details.add(this.messages.text("info.detail.world", online.world()));
        details.add(this.messages.text("info.detail.ping", online.ping()));
        details.add(this.messages.text(online.bedrock() ? "info.detail.bedrock" : "info.detail.java"));
        if (online.afk()) details.add(this.messages.text("info.detail.afk"));
        Component separator = this.messages.text("info.detail.separator");
        this.messages.send(sender, "info.details", Component.join(JoinConfiguration.separator(separator), details));
        Location location = online.location();
        if (location != null && sender.hasPermission(LOCATION_PERMISSION)) {
            this.messages.send(
                    sender,
                    "info.position",
                    location.getBlockX(),
                    location.getBlockY(),
                    location.getBlockZ());
        }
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
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler")
                .requires(source -> source.getSender().hasPermission(PlayerStatsCommand.OTHERS_PERMISSION)));
    }
    // endregion
}
