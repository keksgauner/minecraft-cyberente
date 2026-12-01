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
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.special.AFKDetector;
import de.datenente.cyberente.special.DayNight;
import de.datenente.cyberente.utils.Message;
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

    public InfoCommand(
            Plugin plugin,
            Databases databases,
            TaskScheduler scheduler,
            ServerPlatform platform,
            AFKDetector afkDetector,
            BedrockPlayers bedrockPlayers) {
        super("info", "Infos über den Server oder einen Spieler", "/info [spieler]", List.of());
        this.setPermission("cyberente.info");
        this.plugin = plugin;
        this.databases = databases;
        this.scheduler = scheduler;
        this.platform = platform;
        this.afkDetector = afkDetector;
        this.bedrockPlayers = bedrockPlayers;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (args.length == 0) {
            serverInfo(sender);
        } else if (args.length == 1) {
            if (!args[0].equalsIgnoreCase(sender.getName()) && PlayerStatsCommand.denyOthers(sender)) return true;
            playerInfo(sender, args[0]);
        } else {
            Message.send(sender, "<red>Benutze /info [spieler]</red>");
        }
        return true;
    }

    // ---------------------------------------------------------------- server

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
                    Message.send(
                            sender,
                            "<gold>CyberEnte</gold> <gray>{0} auf {1}</gray>",
                            this.plugin.getPluginMeta().getVersion(),
                            this.platform.getName());
                    Message.send(
                            sender,
                            "<gray>Spieler online:</gray> <white>{0}</white> <dark_gray>/</dark_gray> <gray>bekannt:</gray> <white>{1}</white>",
                            online,
                            error == null ? known : "?");
                    Message.send(
                            sender,
                            "<gray>TPS:</gray> <white>{0}</white> <dark_gray>\u00B7</dark_gray> <gray>Welten:</gray> <white>{1}</white> <dark_gray>\u00B7</dark_gray> <gray>Uhrzeit:</gray> <white>{2} Uhr</white>",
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

    // ---------------------------------------------------------------- player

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
                        Message.send(sender, PlayerStatsCommand.DATABASE_ERROR);
                    } else if (info == null) {
                        Message.send(sender, "<red>{0} war noch nie auf dem Server.</red>", name);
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

        Message.send(
                sender,
                "<gold>{0}</gold> {1}",
                player.getName(),
                online == null ? Message.text("<gray>(offline)</gray>") : Message.text("<green>(online)</green>"));
        Message.send(sender, "<gray>Erster Besuch:</gray> <white>{0}</white>", TimeFormat.date(player.getFirstJoin()));
        if (online != null) {
            Instant join = player.getLastJoin();
            Message.send(
                    sender,
                    "<gray>Online seit:</gray> <white>{0}</white>",
                    join == null ? "?" : TimeFormat.duration(Duration.between(join, now)));
        } else if (player.getLastLeave() != null) {
            Message.send(
                    sender,
                    "<gray>Zuletzt online:</gray> <white>{0}</white>",
                    TimeFormat.agoWithDate(player.getLastLeave(), now));
        }
        Message.send(
                sender,
                "<gray>Spielzeit:</gray> <white>{0}</white> <dark_gray>\u00B7</dark_gray> <gray>Tode:</gray> <white>{1}</white> <dark_gray>\u00B7</dark_gray> <gray>Homes:</gray> <white>{2}</white>",
                TimeFormat.minutes(player.getPlaytime()),
                player.getDeaths(),
                info.homes());

        if (online == null) return;
        List<String> details = new ArrayList<>();
        details.add("Welt " + online.world());
        details.add(online.ping() + " ms");
        details.add(online.bedrock() ? "Bedrock" : "Java");
        if (online.afk()) details.add("AFK");
        Message.send(sender, "<gray>{0}</gray>", String.join(" \u00B7 ", details));
        Location location = online.location();
        if (location != null && sender.hasPermission(LOCATION_PERMISSION)) {
            Message.send(
                    sender,
                    "<gray>Position:</gray> <white>{0} {1} {2}</white>",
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
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (args.length != 1 || !this.testPermissionSilent(sender)) return List.of();
        if (!sender.hasPermission(PlayerStatsCommand.OTHERS_PERMISSION)) {
            return Message.filter(List.of(sender.getName()), args[0]);
        }
        return Message.filter(
                Bukkit.getOnlinePlayers().stream().map(Player::getName).toList(), args[0]);
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler")
                .requires(source -> source.getSender().hasPermission(PlayerStatsCommand.OTHERS_PERMISSION)));
    }
}
