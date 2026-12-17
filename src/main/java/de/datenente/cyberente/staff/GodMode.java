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
package de.datenente.cyberente.staff;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * {@code /god}: no damage and no hunger. The state is kept in the player's PersistentDataContainer, so it survives
 * rejoins and restarts (like the death message switch). Only void damage and {@code /kill} still hurt, else a god
 * player falling into the void would fall forever. Read and written on the player's thread.
 */
public class GodMode implements Listener {

    final NamespacedKey key;

    public GodMode(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "god_mode");
    }

    public boolean isGod(Player player) {
        return Boolean.TRUE.equals(player.getPersistentDataContainer().get(this.key, PersistentDataType.BOOLEAN));
    }

    /** Switches god mode; returns the new state. On the player's thread. */
    public boolean toggle(Player player) {
        boolean on = !isGod(player);
        if (on) {
            player.getPersistentDataContainer().set(this.key, PersistentDataType.BOOLEAN, true);
            player.setFireTicks(0);
        } else {
            player.getPersistentDataContainer().remove(this.key);
        }
        return on;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent damageEvent) {
        if (!(damageEvent.getEntity() instanceof Player player) || !isGod(player)) return;
        EntityDamageEvent.DamageCause cause = damageEvent.getCause();
        if (cause == EntityDamageEvent.DamageCause.VOID || cause == EntityDamageEvent.DamageCause.KILL) return;
        damageEvent.setCancelled(true);
        if (cause == EntityDamageEvent.DamageCause.FIRE_TICK) player.setFireTicks(0);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHunger(FoodLevelChangeEvent hungerEvent) {
        if (!(hungerEvent.getEntity() instanceof Player player) || !isGod(player)) return;
        if (hungerEvent.getFoodLevel() < player.getFoodLevel()) hungerEvent.setCancelled(true);
    }
}
