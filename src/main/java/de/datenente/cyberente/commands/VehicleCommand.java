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
import de.datenente.cyberente.listeners.VehicleListener;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class VehicleCommand extends Command implements TreeCommand {

    final VehicleListener vehicleListener;

    public VehicleCommand(VehicleListener vehicleListener) {
        super("vehicle", "Fahre mit dem Auto", "/vehicle [farbe]", List.of("av", "auto"));
        this.setPermission("cyberente.vehicle");
        this.vehicleListener = vehicleListener;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;

        if (!(sender instanceof Player player)) {
            Message.send(sender, "<red>Dieser Befehl kann nur von einem Spieler ausgeführt werden.</red>");
            return true;
        }

        if (args.length == 0) {
            this.vehicleListener.spawnCar(player, VehicleListener.DEFAULT_COLOR);
            return true;
        }
        if (args.length == 1 && VehicleListener.COLORS.containsKey(args[0].toLowerCase(Locale.ROOT))) {
            this.vehicleListener.spawnCar(player, args[0]);
            return true;
        }

        Message.send(
                sender,
                "<red>Benutze /vehicle [farbe]</red> <gray>(kurz: /av, /auto) Farben: {0}</gray>",
                String.join(", ", VehicleListener.COLOR_NAMES));
        return true;
    }

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (args.length == 1 && this.testPermissionSilent(sender)) {
            return Message.filter(VehicleListener.COLOR_NAMES, args[0]);
        }
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, VehicleListener.COLOR_NAMES, null);
    }
}
