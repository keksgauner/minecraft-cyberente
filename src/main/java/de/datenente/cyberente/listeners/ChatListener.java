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
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.PlayerFormatting;
import io.papermc.paper.event.player.AsyncChatEvent;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextReplacementConfig;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

public class ChatListener implements Listener {

    static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    static final Pattern PING_PATTERN = Pattern.compile("@[a-zA-Z0-9_.]+");
    static final Pattern LINK_PATTERN = Pattern.compile("https?://(?:www\\.)?[^\\s/$.?#].[^\\s\"]*");
    static final TextColor PING_COLOR = TextColor.color(0xFB4EE9);

    /** Permission for the full MiniMessage tag set (click, hover, insertion, ...). Default: op. */
    static final String ADVANCED_CHAT_PERMISSION = "cyberente.chat.advanced";

    final TaskScheduler scheduler;

    public ChatListener(TaskScheduler scheduler) {
        this.scheduler = scheduler;
    }

    @EventHandler(ignoreCancelled = true)
    public void onAsyncChat(AsyncChatEvent chatEvent) {
        Player player = chatEvent.getPlayer();
        String currentTime = LocalTime.now().format(TIME_FORMAT);
        String plainMessage = PlainTextComponentSerializer.plainText().serialize(chatEvent.message());

        // . is hidden in the chat. lg KeksGauner
        if (plainMessage.startsWith(".")) {
            chatEvent.setCancelled(true);
            return;
        }

        // Style tags for everybody, the full tag set for OPs (ADR-011)
        MiniMessage userMiniMessage = player.hasPermission(ADVANCED_CHAT_PERMISSION)
                ? PlayerFormatting.ADVANCED_MINI_MESSAGE
                : PlayerFormatting.STYLE_MINI_MESSAGE;
        Component userMessage = userMiniMessage.deserialize(plainMessage);
        userMessage = linkMessage(userMessage);
        userMessage = pingMessage(userMessage);

        Component finalMessage = Message.text(
                "<hover:show_text:'<gold>{0}</gold>'><dark_green>{1}</dark_green></hover> <gray>></gray> {2}",
                currentTime, player.getName(), userMessage);

        // Same output for every viewer (and the console), no cancel + rebroadcast needed
        chatEvent.renderer((source, sourceDisplayName, message, viewer) -> finalMessage);
    }

    Component pingMessage(Component message) {
        return message.replaceText(TextReplacementConfig.builder()
                .match(PING_PATTERN)
                .replacement((match, builder) -> {
                    String mention = match.group();
                    notifyMentioned(mention.substring(1));
                    return Component.text(mention, PING_COLOR).decorate(TextDecoration.ITALIC);
                })
                .build());
    }

    void notifyMentioned(String name) {
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            if (!onlinePlayer.getName().equalsIgnoreCase(name)) continue;
            // We are on the async chat thread, the location may only be read on the player's region
            this.scheduler.runOn(
                    onlinePlayer,
                    () -> onlinePlayer.playSound(onlinePlayer.getLocation(), Sound.BLOCK_NOTE_BLOCK_BIT, 1, 1),
                    null);
        }
    }

    Component linkMessage(Component message) {
        return message.replaceText(TextReplacementConfig.builder()
                .match(LINK_PATTERN)
                .replacement((match, builder) -> {
                    String url = match.group();
                    return Component.text(url, NamedTextColor.GREEN)
                            .clickEvent(ClickEvent.openUrl(url))
                            .hoverEvent(HoverEvent.showText(Component.text("Link öffnen", NamedTextColor.GOLD)));
                })
                .build());
    }
}
