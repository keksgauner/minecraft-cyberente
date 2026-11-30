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

import de.datenente.cyberente.utils.Message;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** Own join and leave messages: {@code [+] Name} / {@code [-] Name}, the time on hover. */
public class JoinLeaveListener implements Listener {

    static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    static final String TEMPLATE =
            "<dark_gray>[</dark_gray>{0}<dark_gray>]</dark_gray> <hover:show_text:'<gold>{1}</gold>'><color:#ADF3FD>{2}</color></hover>";
    static final Component JOIN_SIGN = Message.text("<green>+</green>");
    static final Component LEAVE_SIGN = Message.text("<dark_red>-</dark_red>");

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent joinEvent) {
        joinEvent.joinMessage(message(JOIN_SIGN, joinEvent.getPlayer()));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent quitEvent) {
        quitEvent.quitMessage(message(LEAVE_SIGN, quitEvent.getPlayer()));
    }

    static Component message(Component sign, Player player) {
        return Message.text(TEMPLATE, sign, LocalTime.now().format(TIME_FORMAT), player.getName());
    }
}
