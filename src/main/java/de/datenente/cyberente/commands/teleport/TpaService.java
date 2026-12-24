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

import de.datenente.cyberente.menu.MenuDialogs;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jspecify.annotations.Nullable;

/**
 * Teleport requests between players ({@code /tpa}, {@code /tpahere}, {@code /tpaccept}, {@code /tpdeny}): the target
 * gets clickable buttons in the chat (Java) or a form (Bedrock, Paper dialog via Geyser). After accepting, the player
 * who is teleported waits {@code tpaWarmupSeconds} ({@link TeleportWarmup}).
 *
 * <p>Folia: requests and warmups live in thread-safe maps; everything at a player runs on his thread, the position of
 * the destination is read on the destination's thread.
 */
public class TpaService implements Listener {

    public static final String PERMISSION = "cyberente.tpa";

    static final long TICKS_PER_SECOND = 20L;

    /**
     * Times from config.json ({@code teleport}).
     *
     * @param timeoutSeconds a request expires after this
     * @param cooldownSeconds waiting time between two requests of a player
     * @param warmupSeconds countdown before the teleport, 0 = at once
     */
    public record Settings(int timeoutSeconds, int cooldownSeconds, int warmupSeconds) {}

    final TaskScheduler scheduler;
    final Messages messages;
    final BedrockPlayers bedrockPlayers;
    final MenuDialogs dialogs;
    final Settings settings;
    final TpaBook book;
    final TeleportWarmup warmup;

    public TpaService(
            TaskScheduler scheduler,
            Messages messages,
            BedrockPlayers bedrockPlayers,
            MenuDialogs dialogs,
            TeleportWarmup warmup,
            Settings settings) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.bedrockPlayers = bedrockPlayers;
        this.dialogs = dialogs;
        this.settings = settings;
        this.warmup = warmup;
        this.book = new TpaBook(
                TimeUnit.SECONDS.toNanos(settings.timeoutSeconds()),
                TimeUnit.SECONDS.toNanos(settings.cooldownSeconds()));
    }

    /** What the target clicked or typed. */
    public enum Answer {
        ACCEPT,
        DENY
    }

    // region Requests
    /** {@code /tpa <target>} or {@code /tpahere <target>}; on the requester's thread. */
    public void request(Player requester, Player target, TpaBook.Direction direction) {
        if (target.equals(requester)) {
            this.messages.send(requester, "tpa.self");
            return;
        }
        long now = System.nanoTime();
        long wait = this.book.cooldownLeft(requester.getUniqueId(), now);
        if (wait > 0) {
            this.messages.send(
                    requester, "tpa.cooldown", Math.max(1, TimeUnit.NANOSECONDS.toSeconds(wait + 999_999_999L)));
            return;
        }
        TpaBook.Request request =
                this.book.add(requester.getUniqueId(), requester.getName(), target.getUniqueId(), direction, now);
        this.messages.send(
                requester,
                direction == TpaBook.Direction.HERE ? "tpa.sent-here" : "tpa.sent",
                target.getName(),
                this.settings.timeoutSeconds());
        this.scheduler.runOn(target, () -> ask(target, request), null);
        this.scheduler.runGlobalLater(
                () -> {
                    if (!this.book.expire(request, System.nanoTime())) return;
                    tell(request.requester(), "tpa.expired-requester", target.getName());
                    tell(request.target(), "tpa.expired-target", request.requesterName());
                },
                this.settings.timeoutSeconds() * TICKS_PER_SECOND + 1);
    }

    /** Shows the request to the target: buttons in the chat, or a form on Bedrock. On the target's thread. */
    void ask(Player target, TpaBook.Request request) {
        String name = request.requesterName();
        String key = request.direction() == TpaBook.Direction.HERE ? "tpa.request-here" : "tpa.request";
        if (this.bedrockPlayers.isBedrock(target)) {
            ActionButton accept = this.dialogs.button(
                    this.messages.text("tpa.button.accept"),
                    (clicker, view) -> answer(clicker, name, request.number(), Answer.ACCEPT));
            ActionButton deny = this.dialogs.button(
                    this.messages.text("tpa.button.deny"),
                    (clicker, view) -> answer(clicker, name, request.number(), Answer.DENY));
            DialogBase base = DialogBase.builder(this.messages.text("tpa.dialog.title"))
                    .body(List.of(
                            DialogBody.plainMessage(this.messages.text(key, name, this.settings.timeoutSeconds()))))
                    .build();
            this.dialogs.showDialog(target, base, DialogType.confirmation(accept, deny));
            return;
        }
        target.sendMessage(this.messages.text(key, name, this.settings.timeoutSeconds()));
        Component accept = this.messages
                .text("tpa.button.accept")
                .clickEvent(ClickEvent.runCommand("/tpaccept " + name + " " + request.number()));
        Component deny = this.messages
                .text("tpa.button.deny")
                .clickEvent(ClickEvent.runCommand("/tpdeny " + name + " " + request.number()));
        target.sendMessage(accept.append(Component.space()).append(deny));
    }

    /**
     * {@code /tpaccept [name [number]]} or {@code /tpdeny [name [number]]}; on the target's thread. With a number (the
     * buttons) only exactly that request is answered: if the requester replaced it meanwhile (e.g. {@code /tpa} by
     * {@code /tpahere}), nothing happens and the target is told. Without a number the current request is answered.
     *
     * @param number the request's {@link TpaBook.Request#number()}, 0 = the current one
     */
    public void answer(Player target, @Nullable String requesterName, long number, Answer answer) {
        UUID requesterId = null;
        if (requesterName != null) {
            Player requester = Bukkit.getPlayerExact(requesterName);
            if (requester == null) {
                this.messages.send(target, "tpa.none-from", requesterName);
                return;
            }
            requesterId = requester.getUniqueId();
        }
        long now = System.nanoTime();
        Optional<TpaBook.Request> taken = requesterId != null && number > 0
                ? this.book.take(target.getUniqueId(), requesterId, number, now)
                : this.book.take(target.getUniqueId(), requesterId, now);
        if (taken.isEmpty()) {
            if (requesterName == null) {
                this.messages.send(target, "tpa.none");
            } else if (number > 0 && this.book.has(target.getUniqueId(), requesterId, now)) {
                this.messages.send(target, "tpa.changed", requesterName);
            } else {
                this.messages.send(target, "tpa.none-from", requesterName);
            }
            return;
        }
        TpaBook.Request request = taken.get();
        Player requester = Bukkit.getPlayer(request.requester());
        if (requester == null) {
            this.messages.send(target, "common.player-offline", request.requesterName());
            return;
        }
        if (answer == Answer.DENY) {
            this.messages.send(target, "tpa.denied-target", request.requesterName());
            tell(request.requester(), "tpa.denied-requester", target.getName());
            return;
        }
        this.messages.send(target, "tpa.accepted-target", request.requesterName());
        tell(request.requester(), "tpa.accepted-requester", target.getName());
        boolean here = request.direction() == TpaBook.Direction.HERE;
        Player mover = here ? target : requester;
        Player destination = here ? requester : target;
        this.scheduler.runOn(
                mover,
                () -> this.warmup.start(mover, this.settings.warmupSeconds(), destination, moving -> {
                    Player stillOnline = Bukkit.getPlayer(destination.getUniqueId());
                    if (stillOnline == null) {
                        this.messages.send(moving, "common.player-left", destination.getName());
                        return;
                    }
                    teleport(moving, stillOnline);
                }),
                null);
    }

    /** The player picker of {@code /tpa} without a name (Java and Bedrock): one button per visible player. */
    public void pick(Player requester, TpaBook.Direction direction) {
        boolean here = direction == TpaBook.Direction.HERE;
        List<ActionButton> buttons = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(requester) || !requester.canSee(online)) continue;
            String name = online.getName();
            buttons.add(this.dialogs.button(
                    Component.text(name),
                    (clicker, view) -> clicker.performCommand((here ? "tpahere " : "tpa ") + name)));
        }
        if (buttons.isEmpty()) {
            this.messages.send(requester, "tpa.nobody");
            return;
        }
        ActionButton close =
                ActionButton.builder(this.messages.text("menu.close")).build();
        DialogBase base = DialogBase.builder(this.messages.text(here ? "tpa.pick.title-here" : "tpa.pick.title"))
                .build();
        this.dialogs.showDialog(
                requester,
                base,
                DialogType.multiAction(buttons).columns(2).exitAction(close).build());
    }
    // endregion

    // region Teleport
    /** Reads the destination's position on its thread, then teleports the mover on his. */
    void teleport(Player mover, Player destination) {
        this.scheduler.runOn(
                destination,
                () -> {
                    Location location = destination.getLocation();
                    String name = destination.getName();
                    this.scheduler.runOn(
                            mover,
                            () -> mover.teleportAsync(location, PlayerTeleportEvent.TeleportCause.PLUGIN)
                                    .thenAccept(success ->
                                            tell(mover.getUniqueId(), success ? "tpa.teleported" : "tpa.failed", name)),
                            null);
                },
                () -> tell(mover.getUniqueId(), "common.player-left", destination.getName()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent quitEvent) {
        this.book.removeAll(quitEvent.getPlayer().getUniqueId());
    }
    // endregion

    /** A message to an online player on his thread; nothing if he is offline. */
    void tell(UUID playerId, String key, Object... replacements) {
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) this.scheduler.runOn(player, () -> this.messages.send(player, key, replacements), null);
    }
}
