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
package de.datenente.cyberente.updater.server;

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.updater.Backups;
import de.datenente.cyberente.updater.MessageLine;
import de.datenente.cyberente.updater.UpdateOutput;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * The commands of the server software update (ADR-034): {@code /cyberente update server [check]},
 * {@code /cyberente update server install [<version> [confirm]]} and {@code /cyberente update info server}. HTTP and
 * file I/O run on the async scheduler ({@link ServerUpdates}), the answer on the sender's thread
 * ({@link UpdateOutput}). Nothing runs on its own: no check on start, no timer, no automatic restart.
 */
public final class ServerCommands {

    /** Permission for {@code /cyberente update server} and {@code info server}. */
    public static final String PERMISSION = "cyberente.update.server";

    /** The word after the version that confirms another Minecraft version. */
    public static final String CONFIRM = "confirm";

    /** Notices on join come after the join messages (like the updater's). */
    static final long JOIN_NOTICE_DELAY_TICKS = 60L;

    final ServerUpdates updates;
    final TaskScheduler scheduler;
    final UpdateOutput output;
    final ServerView view;
    /** {@code enabled} of {@code updater.json}: off = only the notice that the updater is off. */
    final BooleanSupplier enabled;
    /** The brand of the running server, for the notice that it is not supported. */
    final String brand;

    final Supplier<Backups> backups;
    final Supplier<Duration> retention;

    public ServerCommands(
            ServerUpdates updates,
            TaskScheduler scheduler,
            UpdateOutput output,
            ServerView view,
            BooleanSupplier enabled,
            String brand,
            Supplier<Backups> backups,
            Supplier<Duration> retention) {
        this.updates = updates;
        this.scheduler = scheduler;
        this.output = output;
        this.view = view;
        this.enabled = enabled;
        this.brand = brand;
        this.backups = backups;
        this.retention = retention;
    }

    public void stop() {
        this.updates.stop();
    }

    /** Versions for tab completion of {@code install}. */
    public List<String> versions() {
        return this.updates.versions();
    }

    /** False (with an answer) if the updater is off or the server is not Paper or Folia. Sender's thread. */
    boolean ready(CommandSender sender) {
        if (!this.enabled.getAsBoolean()) {
            this.output.now(sender, "updater.off");
            return false;
        }
        if (this.updates.platform().isEmpty()) {
            this.output.now(sender, "updater.server.unsupported", this.brand);
            return false;
        }
        return true;
    }

    /** {@code /cyberente update server [check]}: newest build of the running version and newer versions. */
    public void check(CommandSender sender) {
        if (!ready(sender)) return;
        this.output.now(sender, "updater.server.checking");
        this.scheduler.runAsync(() -> {
            try {
                ServerCheck check = this.updates.check();
                send(sender, this.view.check(check));
            } catch (IOException | RuntimeException ex) {
                this.updates.logFailure("check", ex);
                this.output.reply(sender, List.of(MessageLine.of("updater.server.check-failed")));
            }
        });
    }

    /**
     * {@code /cyberente update server install [<version> [confirm]]}: the newest build of the running version or,
     * after the warning and {@code confirm}, of a newer version.
     */
    public void install(CommandSender sender, @Nullable String version, boolean confirmed) {
        if (!ready(sender)) return;
        this.output.now(sender, "updater.server.installing");
        this.scheduler.runAsync(() -> {
            try {
                ServerInstall result = this.updates.install(version, confirmed);
                ServerPlatform platform = this.updates.platform().orElseThrow();
                send(
                        sender,
                        this.view.install(
                                result, platform, this.updates.runningJar.get().orElse(null)));
            } catch (IOException | RuntimeException ex) {
                this.updates.logFailure("installation", ex);
                this.output.reply(sender, List.of(MessageLine.of("updater.server.failed")));
            }
        });
    }

    /** {@code /cyberente update info server}: state, channel, last check (no request), pending, backups. Async. */
    public void info(CommandSender sender, boolean manage) {
        Optional<ServerPlatform> platform = this.updates.platform();
        if (platform.isEmpty()) {
            this.output.now(sender, "updater.server.unsupported", this.brand);
            return;
        }
        this.scheduler.runAsync(() -> {
            ServerInfo info = new ServerInfo(
                    platform.get(),
                    this.updates.runningJar.get().orElse(null),
                    this.updates.channels(),
                    this.updates.lastCheck(),
                    this.updates.pending(),
                    this.backups.get().summary(List.of(platform.get().project() + RunningJar.JAR_EXTENSION)),
                    this.retention.get());
            send(sender, this.view.info(info, manage));
        });
    }

    /** On join of an OP: an installed server jar waits for the restart. */
    public void notifyJoin(Player player) {
        Optional<String> pending = this.updates.pending();
        if (pending.isEmpty() || this.updates.isStopped() || !player.hasPermission(PERMISSION)) return;
        this.output.toPlayerLater(
                player,
                List.of(MessageLine.of("updater.server.restart-pending", pending.get())),
                JOIN_NOTICE_DELAY_TICKS);
    }

    void send(CommandSender sender, List<Component> lines) {
        this.output.run(sender, () -> lines.forEach(sender::sendMessage));
    }
}
