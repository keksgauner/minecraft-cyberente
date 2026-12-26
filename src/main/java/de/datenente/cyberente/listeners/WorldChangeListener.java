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

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.moon.MoonRules;
import de.datenente.cyberente.utils.worlds.generators.MarsGenerator;
import de.datenente.cyberente.utils.worlds.generators.MoonGenerator;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/** Game mode and effects of moon and Mars. The items: {@code inventories/GroupInventories}. */
public class WorldChangeListener implements Listener {

    private final MoonRules moonRules;
    private final Messages messages;

    public WorldChangeListener(MoonRules moonRules, Messages messages) {
        this.moonRules = moonRules;
        this.messages = messages;
    }

    @EventHandler
    public void onPerWorldMode(PlayerChangedWorldEvent changedWorldEvent) {
        Player player = changedWorldEvent.getPlayer();
        World fromWorld = changedWorldEvent.getFrom();
        World world = player.getWorld();

        // Reset player effects & gamemode
        if (fromWorld.getGenerator() instanceof MoonGenerator || fromWorld.getGenerator() instanceof MarsGenerator) {
            player.removePotionEffect(PotionEffectType.SLOW_FALLING);
            player.removePotionEffect(PotionEffectType.JUMP_BOOST);
            player.setGameMode(GameMode.SURVIVAL);
        }

        if (world.getGenerator() instanceof MoonGenerator) {
            this.moonRules.enter(player);
            this.messages.send(player, "worlds.welcome-moon");
            return;
        }

        if (world.getGenerator() instanceof MarsGenerator) {
            // player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, PotionEffect.INFINITE_DURATION, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, PotionEffect.INFINITE_DURATION, 1));
            player.setGameMode(GameMode.CREATIVE);

            this.messages.send(player, "worlds.welcome-mars");
            return;
        }
    }
}
