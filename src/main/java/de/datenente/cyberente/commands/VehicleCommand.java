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
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.vehicles.HornKind;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class VehicleCommand extends Command implements TreeCommand {

    /** {@code /vehicle horn} (German {@code hupe}). */
    static final List<String> HORN_WORDS = List.of("horn", "hupe");

    final VehicleListener vehicleListener;

    final Messages messages;

    public VehicleCommand(VehicleListener vehicleListener, Messages messages) {
        super(
                "vehicle",
                messages.raw("command.vehicle.description"),
                messages.raw("command.vehicle.usage"),
                List.of("auto", "car", "a", "av"));
        this.setPermission("cyberente.vehicle");
        this.vehicleListener = vehicleListener;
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
            this.vehicleListener.spawnCar(player, VehicleListener.DEFAULT_COLOR);
            return true;
        }
        String first = args[0].toLowerCase(Locale.ROOT);
        if (HORN_WORDS.contains(first)) {
            horn(player, args);
            return true;
        }
        String color = args.length == 1 ? first : null;
        if (color != null && VehicleListener.COLORS.containsKey(color)) {
            this.vehicleListener.spawnCar(player, color);
            return true;
        }

        this.messages.send(sender, "vehicle.usage", String.join(", ", VehicleListener.COLOR_NAMES));
        return true;
    }

    /** {@code /vehicle horn [art]}: switches to the given horn, or to the other one. */
    void horn(Player player, String[] args) {
        if (args.length > 2) {
            this.messages.send(player, "vehicle.horn.usage");
            return;
        }
        HornKind kind;
        if (args.length == 2) {
            String kindName = args[1];
            Optional<HornKind> parsed = HornKind.parse(kindName);
            if (parsed.isEmpty()) {
                this.messages.send(player, "vehicle.horn.usage");
                return;
            }
            kind = parsed.get();
        } else {
            kind = this.vehicleListener.hornOf(player).next();
        }
        this.vehicleListener.setHorn(player, kind);
        this.messages.send(player, "vehicle.horn.changed", this.messages.raw(kind.messageKey()));
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, VehicleListener.COLOR_NAMES, null);
        for (String word : HORN_WORDS) {
            root.then(nodes.choices(nodes.literal(word), HornKind.inputs(), null));
        }
    }
}
