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
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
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

    final NamespacedKey optOutKey;

    public DeathMessagesCommand(Plugin plugin) {
        super(
                "deathmessages",
                "Todesnachrichten für die eigenen Tode an- oder abschalten",
                "/deathmessages [on|off]",
                List.of("todesnachrichten"));
        this.setPermission("cyberente.deathmessages");
        this.optOutKey = DeathMessageListener.optOutKey(plugin);
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            Message.send(sender, "<red>Dieser Befehl kann nur von einem Spieler ausgeführt werden.</red>");
            return true;
        }
        PersistentDataContainer container = player.getPersistentDataContainer();
        boolean off = Boolean.TRUE.equals(container.get(this.optOutKey, PersistentDataType.BOOLEAN));
        boolean enable;
        if (args.length == 0) {
            enable = off;
        } else if (args.length == 1 && (args[0].equalsIgnoreCase("on") || args[0].equalsIgnoreCase("an"))) {
            enable = true;
        } else if (args.length == 1 && (args[0].equalsIgnoreCase("off") || args[0].equalsIgnoreCase("aus"))) {
            enable = false;
        } else {
            Message.send(player, "<red>Benutze /deathmessages [on|off]</red>");
            return true;
        }

        if (enable) {
            container.remove(this.optOutKey);
            Message.send(player, "<green>Todesnachrichten für deine Tode sind an.</green>");
        } else {
            container.set(this.optOutKey, PersistentDataType.BOOLEAN, true);
            Message.send(player, "<gray>Todesnachrichten für deine Tode sind aus.</gray>");
        }
        return true;
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (args.length == 1 && this.testPermissionSilent(sender)) return Message.filter(List.of("on", "off"), args[0]);
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, List.of("on", "off", "an", "aus"), null);
    }
}
