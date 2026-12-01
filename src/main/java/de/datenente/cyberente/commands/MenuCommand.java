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
import de.datenente.cyberente.menu.MenuItem;
import de.datenente.cyberente.menu.QuickMenu;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /menu}: opens the quick menu (a dialog, a form on Bedrock); {@code /menu item} hands out the menu item. */
public class MenuCommand extends Command implements TreeCommand {

    /** Subcommand that hands out the menu item. */
    static final String ITEM = "item";

    final QuickMenu quickMenu;
    final MenuItem menuItem;
    final Messages messages;

    public MenuCommand(QuickMenu quickMenu, MenuItem menuItem, Messages messages) {
        super("menu", messages.raw("command.menu.description"), messages.raw("command.menu.usage"), List.of("m"));
        this.setPermission(QuickMenu.PERMISSION);
        this.quickMenu = quickMenu;
        this.menuItem = menuItem;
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
        if (args.length == 0) {
            // Commands run on the player's thread
            this.quickMenu.open(player);
            return true;
        }
        String subcommand = args[0].toLowerCase(Locale.ROOT);
        if (subcommand.equals(ITEM)) {
            giveItem(player);
            return true;
        }
        this.messages.send(sender, "common.usage", this.getUsage());
        return true;
    }

    /** {@code /menu item}: one menu item per player, a full inventory drops it at the feet. */
    void giveItem(Player player) {
        if (this.menuItem.hasMenuItem(player)) {
            this.messages.send(player, "menu.item.has");
            return;
        }
        player.getInventory()
                .addItem(this.menuItem.create())
                .values()
                .forEach(rest -> player.getWorld().dropItemNaturally(player.getLocation(), rest));
        this.messages.send(player, "menu.item.received");
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, List.of(ITEM), null);
    }
}
