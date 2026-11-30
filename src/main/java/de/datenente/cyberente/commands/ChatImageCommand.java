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
package de.datenente.cyberente.commands;

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.ChatImage;
import de.datenente.cyberente.utils.Message;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Downloads an image asynchronously (see {@link ChatImage#imageFromURL(String)} for the SSRF and
 * size limits) and shows it in the chat of every online player.
 */
public class ChatImageCommand extends Command {

    public static final String PERMISSION = "cyberente.chatimage";
    public static final String BYPASS_COOLDOWN_PERMISSION = "cyberente.chatimage.bypasscooldown";
    static final long COOLDOWN_SECONDS = 30;
    static final long COOLDOWN_NANOS = TimeUnit.SECONDS.toNanos(COOLDOWN_SECONDS);
    static final int MAX_WIDTH = 60;
    static final int MAX_HEIGHT = 40;
    static final int DEFAULT_PLAYER_WIDTH = 30;
    static final int DEFAULT_PLAYER_HEIGHT = 20;
    static final int DEFAULT_CONSOLE_WIDTH = 50;
    static final int DEFAULT_CONSOLE_HEIGHT = 30;
    static final String LOAD_ERROR = "<red>Das Bild konnte nicht geladen werden!</red>";

    final Logger logger;
    final TaskScheduler scheduler;

    // Commands of different players can run on different region threads (Folia)
    /** Last accepted /ci per player, {@link System#nanoTime()}. Expired entries are pruned on access. */
    final Map<UUID, Long> lastUse = new ConcurrentHashMap<>();
    /** Players with an image download in flight, at most one each. */
    final Set<UUID> inFlight = ConcurrentHashMap.newKeySet();

    public ChatImageCommand(Logger logger, TaskScheduler scheduler) {
        super("chatimage", "Sende im Chat ein Bild.", "/ci <url> [breite höhe]", List.of("ci"));
        this.setPermission(PERMISSION);
        this.logger = logger;
        this.scheduler = scheduler;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {

        if (!sender.hasPermission(PERMISSION)) {
            Message.send(sender, "<red>Dazu hast du keine Berechtigung!</red>");
            return true;
        }

        if (args.length != 1 && args.length != 3) {
            Message.send(
                    sender,
                    "<red>Bitte gib eine URL an!</red> <green>Beispiel: /ci https://example.com/image.png breite höhe</green>");
            return true;
        }

        int playerWidth = DEFAULT_PLAYER_WIDTH;
        int playerHeight = DEFAULT_PLAYER_HEIGHT;
        int consoleWidth = DEFAULT_CONSOLE_WIDTH;
        int consoleHeight = DEFAULT_CONSOLE_HEIGHT;
        if (args.length == 3) {
            try {
                playerWidth = consoleWidth = Integer.parseInt(args[1]);
                playerHeight = consoleHeight = Integer.parseInt(args[2]);
            } catch (NumberFormatException ex) {
                Message.send(sender, "<red>Die Breite und Höhe müssen Zahlen sein!</red>");
                return true;
            }
            if (playerWidth < 1 || playerWidth > MAX_WIDTH || playerHeight < 1 || playerHeight > MAX_HEIGHT) {
                Message.send(
                        sender,
                        "<red>Die Breite muss zwischen 1 und {0}, die Höhe zwischen 1 und {1} liegen!</red>",
                        MAX_WIDTH,
                        MAX_HEIGHT);
                return true;
            }
        }

        UUID playerId = sender instanceof Player player ? player.getUniqueId() : null;
        if (playerId != null && !this.acquire(sender, playerId)) return true;

        String url = args[0];
        boolean toConsole = sender instanceof ConsoleCommandSender;
        int finalPlayerWidth = playerWidth, finalPlayerHeight = playerHeight;
        int finalConsoleWidth = consoleWidth, finalConsoleHeight = consoleHeight;

        this.scheduler.runAsync(() -> {
            List<Component> playerLines;
            List<Component> consoleLines;
            try {
                BufferedImage image = ChatImage.imageFromURL(url);
                playerLines = ChatImage.componentList(image, finalPlayerWidth, finalPlayerHeight);
                consoleLines =
                        toConsole ? ChatImage.componentList(image, finalConsoleWidth, finalConsoleHeight) : List.of();
            } catch (ChatImage.ImageRejectedException ex) {
                this.reply(sender, () -> Message.send(sender, "<red>{0}</red>", ex.getMessage()));
                return;
            } catch (IOException | RuntimeException ex) {
                this.logger.log(Level.WARNING, "Image cannot be loaded: " + url, ex);
                this.reply(sender, () -> Message.send(sender, LOAD_ERROR));
                return;
            } finally {
                if (playerId != null) this.inFlight.remove(playerId);
            }

            this.scheduler.runGlobal(() -> {
                if (toConsole) ChatImage.sendComponents(sender, consoleLines);
                for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                    this.scheduler.runOn(onlinePlayer, () -> ChatImage.sendComponents(onlinePlayer, playerLines), null);
                }
            });
        });
        return true;
    }

    /**
     * Checks the in-flight guard (all players) and the cooldown (unless bypassed) and, if both pass,
     * marks the player as downloading and starts the cooldown. Sends the reason and returns false otherwise.
     */
    boolean acquire(CommandSender sender, UUID playerId) {
        long now = System.nanoTime();
        this.lastUse.values().removeIf(time -> now - time >= COOLDOWN_NANOS);

        boolean bypass = sender.hasPermission(BYPASS_COOLDOWN_PERMISSION);
        Long last = this.lastUse.get(playerId);
        if (!bypass && last != null) {
            long remaining = COOLDOWN_NANOS - (now - last);
            long seconds = Math.max(1, (remaining + 999_999_999L) / 1_000_000_000L); // round up
            Message.send(sender, "<red>Bitte warte noch {0} Sekunden.</red>", seconds);
            return false;
        }

        if (!this.inFlight.add(playerId)) { // the guard applies to bypassing players too
            Message.send(sender, "<red>Dein letztes Bild wird noch geladen!</red>");
            return false;
        }
        if (!bypass) this.lastUse.put(playerId, now);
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
        if (!sender.hasPermission(PERMISSION)) {
            return List.of();
        }

        if (args.length == 1) {
            return List.of("https://example.com/image.png");
        }

        if (args.length == 2) {
            return List.of("8", "10", "30");
        }

        if (args.length == 3) {
            return List.of("8", "10", "20");
        }

        return List.of();
    }
}
