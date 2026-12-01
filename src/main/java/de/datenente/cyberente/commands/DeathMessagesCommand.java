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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.listeners.DeathMessageListener;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

/** {@code /deathmessages [on|off]}: death messages for one's own deaths; without argument it toggles. */
public class DeathMessagesCommand extends Command implements TreeCommand {

    /** Words for {@code /deathmessages <choice>}; without a word the setting is toggled. */
    static final List<String> ON = List.of("on", "an");

    static final List<String> OFF = List.of("off", "aus");

    final NamespacedKey optOutKey;

    final Messages messages;

    public DeathMessagesCommand(Plugin plugin, Messages messages) {
        super(
                "deathmessages",
                messages.raw("command.deathmessages.description"),
                messages.raw("command.deathmessages.usage"),
                List.of("todesnachrichten"));
        this.setPermission("cyberente.deathmessages");
        this.optOutKey = DeathMessageListener.optOutKey(plugin);
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return true;
        }
        PersistentDataContainer container = player.getPersistentDataContainer();
        boolean off = Boolean.TRUE.equals(container.get(this.optOutKey, PersistentDataType.BOOLEAN));
        String choice = args.length == 1 ? args[0].toLowerCase(Locale.ROOT) : null;
        boolean enable;
        if (args.length == 0) {
            enable = off;
        } else if (ON.contains(choice)) {
            enable = true;
        } else if (OFF.contains(choice)) {
            enable = false;
        } else {
            this.messages.send(player, "deathmessages.usage");
            return true;
        }

        if (enable) {
            container.remove(this.optOutKey);
            this.messages.send(player, "deathmessages.on");
        } else {
            container.set(this.optOutKey, PersistentDataType.BOOLEAN, true);
            this.messages.send(player, "deathmessages.off");
        }
        return true;
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, ON, null);
        nodes.choices(root, OFF, null);
    }
}
