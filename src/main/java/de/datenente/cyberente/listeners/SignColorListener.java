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
package de.datenente.cyberente.listeners;

import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.LegacyCodes;
import de.datenente.cyberente.utils.PlayerFormatting;
import io.papermc.paper.event.player.PlayerOpenSignEvent;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * Colored signs: players write with {@code &} codes and MiniMessage style tags (same tags as in
 * the chat, see ADR-011). No click/hover tags, not even for OPs.
 *
 * <p>The raw input of a formatted side is kept in the sign's PersistentDataContainer. When the
 * player opens the sign again, they get the raw input (with their codes) instead of the plain
 * text the client would show, so the colors survive editing.
 */
public class SignColorListener implements Listener {

    public static final String PERMISSION = "cyberente.sign.color";

    static final PersistentDataType<?, List<String>> RAW_LINES = PersistentDataType.LIST.strings();

    final TaskScheduler scheduler;
    final NamespacedKey rawFrontKey;
    final NamespacedKey rawBackKey;

    public SignColorListener(Plugin plugin, TaskScheduler scheduler) {
        this.scheduler = scheduler;
        this.rawFrontKey = new NamespacedKey(plugin, "sign_raw_front");
        this.rawBackKey = new NamespacedKey(plugin, "sign_raw_back");
    }

    /**
     * HIGH + ignoreCancelled: protection plugins decide first whether the sign may be edited.
     * Folia: fired on the sign's region thread, the lines are set right here.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSignChange(SignChangeEvent event) {
        boolean allowed = event.getPlayer().hasPermission(PERMISSION);
        List<String> raw = new ArrayList<>(event.lines().size());
        boolean formatted = false;

        for (int i = 0; i < event.lines().size(); i++) {
            String text = plain(event.line(i));
            raw.add(text);
            if (!allowed || !PlayerFormatting.hasFormatting(text)) continue;
            // Every line on its own: an open tag ends with its line
            event.line(i, PlayerFormatting.parseStyle(LegacyCodes.toMiniMessage(text)));
            formatted = true;
        }

        storeRaw(event.getBlock(), event.getSide(), formatted ? raw : null);
    }

    /** Opening a formatted sign again: show the raw input with the codes instead of plain text. */
    @EventHandler(ignoreCancelled = true)
    public void onOpenSign(PlayerOpenSignEvent event) {
        if (event.getCause() != PlayerOpenSignEvent.Cause.INTERACT) return;
        Player player = event.getPlayer();
        if (!player.hasPermission(PERMISSION)) return;
        Sign sign = event.getSign();
        Side side = event.getSide();
        if (readRaw(sign.getPersistentDataContainer(), side) == null) return;

        event.setCancelled(true);
        Location location = sign.getLocation();
        // Not from within the open event itself
        this.scheduler.runAtLater(location, () -> openWithCodes(player, location, side), 1L);
    }

    void openWithCodes(Player player, Location location, Side side) {
        if (!player.isOnline() || player.getWorld() != location.getWorld()) return;
        // A snapshot: changing its lines does not touch the real sign
        if (!(location.getBlock().getState() instanceof Sign sign) || sign.isWaxed()) return;
        List<String> raw = readRaw(sign.getPersistentDataContainer(), side);
        if (raw != null) {
            SignSide signSide = sign.getSide(side);
            for (int i = 0; i < raw.size() && i < signSide.lines().size(); i++) {
                signSide.line(i, Component.text(raw.get(i)));
            }
            // Only this player sees the codes, everybody else keeps seeing the colors
            player.sendBlockUpdate(location, sign);
        }
        player.openSign(sign, side);
    }

    /**
     * The lines of a side as the player would type them: the stored raw input, or for a sign
     * without it the plain text, escaped so it stays plain when it is parsed again.
     */
    public List<String> editableLines(Sign sign, Side side) {
        List<String> raw = readRaw(sign.getPersistentDataContainer(), side);
        if (raw != null) return new ArrayList<>(raw);
        List<String> lines = new ArrayList<>();
        for (Component line : sign.getSide(side).lines()) lines.add(PlayerFormatting.escape(plain(line)));
        return lines;
    }

    /** {@code raw == null} removes the stored input (side without formatting). */
    void storeRaw(Block block, Side side, @Nullable List<String> raw) {
        // Not a snapshot: the change goes straight into the sign, which is saved after the edit
        if (!(block.getState(false) instanceof Sign sign)) return;
        PersistentDataContainer container = sign.getPersistentDataContainer();
        NamespacedKey key = key(side);
        if (raw == null) {
            container.remove(key);
        } else {
            container.set(key, RAW_LINES, raw);
        }
    }

    @Nullable List<String> readRaw(PersistentDataContainer container, Side side) {
        return container.get(key(side), RAW_LINES);
    }

    NamespacedKey key(Side side) {
        return side == Side.BACK ? this.rawBackKey : this.rawFrontKey;
    }

    static String plain(@Nullable Component component) {
        return component == null ? "" : PlainTextComponentSerializer.plainText().serialize(component);
    }
}
