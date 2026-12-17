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

import de.datenente.cyberente.configuration.StorageConfig;
import de.datenente.cyberente.deathmessages.DeathCategory;
import de.datenente.cyberente.deathmessages.DeathMessages;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * A friendly teasing message on death, picked by cause (see {@link DeathCategory}). By default
 * below the vanilla message; players can switch it off for their own deaths
 * ({@code /deathmessages off}, stored in their PersistentDataContainer).
 *
 * <p>Folia: the event comes on the dying player's thread, the server spreads the message.
 */
public class DeathMessageListener implements Listener {

    final DeathMessages messages;
    final StorageConfig storageConfig;
    /** config.json features.deathMessages */
    final boolean enabled;

    final NamespacedKey optOutKey;

    public DeathMessageListener(Plugin plugin, DeathMessages messages, StorageConfig storageConfig, boolean enabled) {
        this.enabled = enabled;
        this.messages = messages;
        this.storageConfig = storageConfig;
        this.optOutKey = optOutKey(plugin);
    }

    /** Set (true) in the player's PersistentDataContainer when they switched the messages off. */
    public static NamespacedKey optOutKey(Plugin plugin) {
        return new NamespacedKey(plugin, "death_messages_off");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDeath(PlayerDeathEvent event) {
        if (!this.enabled) return;
        Player player = event.getEntity();
        if (Boolean.TRUE.equals(player.getPersistentDataContainer().get(this.optOutKey, PersistentDataType.BOOLEAN))) {
            return;
        }
        Component vanilla = event.deathMessage();
        if (vanilla == null) return; // death messages are hidden (game rule or another plugin)

        DamageSource source = event.getDamageSource();
        DeathCategory.Killer killer = DeathCategory.Killer.NONE;
        Component killerName = Component.text("?");
        Player killerPlayer = player.getKiller();
        Entity causing = source.getCausingEntity();
        if (killerPlayer != null && killerPlayer != player) {
            killer = DeathCategory.Killer.PLAYER;
            killerName = Component.text(killerPlayer.getName());
        } else if (causing instanceof Player other && other != player) {
            killer = DeathCategory.Killer.PLAYER;
            killerName = Component.text(other.getName());
        } else if (causing != null && causing != player) {
            killer = DeathCategory.Killer.MOB;
            killerName = name(causing);
        }

        String category = DeathCategory.of(
                source.getDamageType().getKey().getKey(),
                killer,
                this.storageConfig.isSpaceWorld(player.getWorld().getName()));
        Optional<String> template = this.messages.pick(category, player.getUniqueId());
        if (template.isEmpty()) return;

        Component joke = render(
                template.get(), player.getName(), killerName, player.getWorld().getName());
        event.deathMessage(
                this.messages.mode() == DeathMessages.Mode.APPEND
                        ? vanilla.appendNewline().append(joke)
                        : joke);
    }

    /** A mob with a name tag: the tag as plain text (no MiniMessage from players); else the mob type. */
    static Component name(Entity entity) {
        Component custom = entity.customName();
        if (custom != null)
            return Component.text(PlainTextComponentSerializer.plainText().serialize(custom));
        return Component.translatable(entity.getType().translationKey());
    }

    /**
     * The template comes from the operator (MiniMessage allowed); names are inserted as
     * placeholders, never parsed.
     */
    static Component render(String template, String player, Component killer, @Nullable String world) {
        String mini = template.replace("{player}", "<player>")
                .replace("{killer}", "<killer>")
                .replace("{world}", "<world>");
        return MiniMessage.miniMessage()
                .deserialize(
                        mini,
                        Placeholder.unparsed("player", player),
                        Placeholder.component("killer", killer),
                        Placeholder.unparsed("world", world == null ? "" : world))
                .colorIfAbsent(NamedTextColor.GRAY);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.messages.forget(event.getPlayer().getUniqueId());
    }
}
