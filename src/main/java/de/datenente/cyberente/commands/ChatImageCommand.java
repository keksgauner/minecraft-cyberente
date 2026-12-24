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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.ChatImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.jetbrains.annotations.Nullable;

/**
 * Downloads an image asynchronously (see {@link ChatImage#imageFromURL(String)} for the SSRF and
 * size limits) and shows it in the chat of every online player.
 */
public class ChatImageCommand extends Command {

    public static final String PERMISSION = "cyberente.chatimage";
    public static final String BYPASS_COOLDOWN_PERMISSION = "cyberente.chatimage.bypasscooldown";
    static final int DEFAULT_PLAYER_WIDTH = 30;
    static final int DEFAULT_PLAYER_HEIGHT = 20;
    static final int DEFAULT_CONSOLE_WIDTH = 50;
    static final int DEFAULT_CONSOLE_HEIGHT = 30;

    final Logger logger;
    final TaskScheduler scheduler;

    // Commands of different players can run on different region threads (Folia)
    /** Last accepted /ci per player, {@link System#nanoTime()}. Expired entries are pruned on access. */
    final Map<UUID, Long> lastUse = new ConcurrentHashMap<>();
    /** Players with an image download in flight, at most one each. */
    final Set<UUID> inFlight = ConcurrentHashMap.newKeySet();

    final Messages messages;

    /** Waiting time between two images of a player (config.json chatImage.cooldownSeconds). */
    final long cooldownNanos;
    /** Largest picture (config.json chatImage.maxWidth, chatImage.maxHeight). */
    final int maxWidth;

    final int maxHeight;

    public ChatImageCommand(
            Logger logger,
            TaskScheduler scheduler,
            Messages messages,
            int cooldownSeconds,
            int maxWidth,
            int maxHeight) {
        super(
                "chatimage",
                messages.raw("command.chatimage.description"),
                messages.raw("command.chatimage.usage"),
                List.of("ci"));
        this.setPermission(PERMISSION);
        this.logger = logger;
        this.scheduler = scheduler;
        this.messages = messages;
        this.cooldownNanos = TimeUnit.SECONDS.toNanos(cooldownSeconds);
        this.maxWidth = maxWidth;
        this.maxHeight = maxHeight;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {

        if (!sender.hasPermission(PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return true;
        }

        if (args.length != 1 && args.length != 3) {
            this.messages.send(sender, "chatimage.usage");
            return true;
        }

        Optional<Sizes> sizes = sizes(sender, args);
        if (sizes.isEmpty()) return true;

        UUID playerId = sender instanceof Player player ? player.getUniqueId() : null;
        if (playerId != null && !this.acquire(sender, playerId)) return true;

        String url = args[0];
        this.scheduler.runAsync(() -> loadAndSend(sender, playerId, url, sizes.get()));
        return true;
    }

    /** Width and height of an image in characters. */
    record Size(int width, int height) {}

    /** The console shows the image in another default size than the chat. */
    record Sizes(Size player, Size console) {}

    /** The typed size or the defaults; empty (with a message) if the typed size is not usable. */
    Optional<Sizes> sizes(CommandSender sender, String[] args) {
        if (args.length != 3) {
            return Optional.of(new Sizes(
                    new Size(
                            Math.min(DEFAULT_PLAYER_WIDTH, this.maxWidth),
                            Math.min(DEFAULT_PLAYER_HEIGHT, this.maxHeight)),
                    new Size(
                            Math.min(DEFAULT_CONSOLE_WIDTH, this.maxWidth),
                            Math.min(DEFAULT_CONSOLE_HEIGHT, this.maxHeight))));
        }
        String typedWidth = args[1];
        String typedHeight = args[2];
        int width;
        int height;
        try {
            width = Integer.parseInt(typedWidth);
            height = Integer.parseInt(typedHeight);
        } catch (NumberFormatException ex) {
            this.messages.send(sender, "chatimage.size-not-number");
            return Optional.empty();
        }
        if (width < 1 || width > this.maxWidth || height < 1 || height > this.maxHeight) {
            this.messages.send(sender, "chatimage.size-range", this.maxWidth, this.maxHeight);
            return Optional.empty();
        }
        Size size = new Size(width, height);
        return Optional.of(new Sizes(size, size));
    }

    /** Downloads the image and sends it to everyone. Async only. */
    void loadAndSend(CommandSender sender, @Nullable UUID playerId, String url, Sizes sizes) {
        boolean toConsole = sender instanceof ConsoleCommandSender;
        List<Component> playerLines;
        List<Component> consoleLines;
        try {
            BufferedImage image = ChatImage.imageFromURL(url);
            playerLines = lines(image, sizes.player());
            consoleLines = toConsole ? lines(image, sizes.console()) : List.of();
        } catch (ChatImage.ImageRejectedException ex) {
            this.reply(sender, () -> this.messages.send(sender, ex.key(), ex.replacements()));
            return;
        } catch (IOException | RuntimeException ex) {
            this.logger.log(Level.WARNING, "Image cannot be loaded: " + url, ex);
            this.reply(sender, () -> this.messages.send(sender, "chatimage.load-failed"));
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
    }

    static List<Component> lines(BufferedImage image, Size size) {
        return ChatImage.componentList(image, size.width(), size.height());
    }

    /**
     * Checks the in-flight guard (all players) and the cooldown (unless bypassed) and, if both pass,
     * marks the player as downloading and starts the cooldown. Sends the reason and returns false otherwise.
     */
    boolean acquire(CommandSender sender, UUID playerId) {
        long now = System.nanoTime();
        this.lastUse.values().removeIf(time -> now - time >= this.cooldownNanos);

        boolean bypass = sender.hasPermission(BYPASS_COOLDOWN_PERMISSION);
        Long last = this.lastUse.get(playerId);
        if (!bypass && last != null) {
            long remaining = this.cooldownNanos - (now - last);
            long seconds = Math.max(1, (remaining + 999_999_999L) / 1_000_000_000L); // round up
            this.messages.send(sender, "chatimage.cooldown", seconds);
            return false;
        }

        if (!this.inFlight.add(playerId)) { // the guard applies to bypassing players too
            this.messages.send(sender, "chatimage.in-flight");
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
