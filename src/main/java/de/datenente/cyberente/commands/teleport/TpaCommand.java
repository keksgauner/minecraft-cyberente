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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /tpa [spieler]} (to the player) and {@code /tpahere [spieler]} (the player comes to you): a request the player
 * has to accept, see {@link TpaService}. Without a name a picker opens (also the way for Bedrock players).
 */
public class TpaCommand extends Command implements TreeCommand {

    final TpaService service;
    final Messages messages;
    final TpaBook.Direction direction;

    TpaCommand(
            String name,
            String description,
            String usage,
            TpaBook.Direction direction,
            TpaService service,
            Messages messages) {
        super(name, description, usage, List.of());
        this.setPermission(TpaService.PERMISSION);
        this.service = service;
        this.messages = messages;
        this.direction = direction;
    }

    public static TpaCommand tpa(TpaService service, Messages messages) {
        return new TpaCommand(
                "tpa",
                messages.raw("command.tpa.description"),
                messages.raw("command.tpa.usage"),
                TpaBook.Direction.TO_TARGET,
                service,
                messages);
    }

    public static TpaCommand tpaHere(TpaService service, Messages messages) {
        return new TpaCommand(
                "tpahere",
                messages.raw("command.tpahere.description"),
                messages.raw("command.tpahere.usage"),
                TpaBook.Direction.HERE,
                service,
                messages);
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
            this.service.pick(player, this.direction);
            return true;
        }
        if (args.length > 1) {
            this.messages.send(sender, "common.usage", this.getUsage());
            return true;
        }
        String targetName = args[0];
        Player target = Bukkit.getPlayerExact(targetName);
        // Vanished players count as offline
        if (target == null || !player.canSee(target)) {
            this.messages.send(sender, "common.player-offline", targetName);
            return true;
        }
        this.service.request(player, target, this.direction);
        return true;
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.player("spieler"));
    }
}
