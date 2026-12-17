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
package de.datenente.cyberente.commands.staff;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.staff.Vanish;
import org.bukkit.entity.Player;

/** {@code /vanish [spieler]}: switches vanish, see {@link Vanish}. */
public class VanishCommand extends PlayerTargetCommand {

    final Vanish vanish;

    public VanishCommand(Vanish vanish, TaskScheduler scheduler, Messages messages) {
        super(
                "vanish",
                messages.raw("command.vanish.description"),
                messages.raw("command.vanish.usage"),
                Vanish.PERMISSION,
                scheduler,
                messages);
        this.vanish = vanish;
    }

    @Override
    Keys apply(Player target) {
        return this.vanish.toggle(target)
                ? new Keys("vanish.on-self", "vanish.on-other")
                : new Keys("vanish.off-self", "vanish.off-other");
    }
}
