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
package de.datenente.cyberente.moon;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import de.datenente.cyberente.utils.worlds.generators.MoonGenerator;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * The moon is a survival world with low gravity (potion effects). Entering and leaving is handled by
 * {@code WorldChangeListener}; this keeps the gravity while a player is there.
 */
public final class MoonRules implements Listener {

    static final int GRAVITY_AMPLIFIER = 2;

    static final List<PotionEffectType> GRAVITY = List.of(PotionEffectType.SLOW_FALLING, PotionEffectType.JUMP_BOOST);

    /** Set once a player was switched to survival on the moon; up to 3.9.7 the moon was a creative world. */
    final NamespacedKey survivalKey;

    public MoonRules(Plugin plugin) {
        this.survivalKey = new NamespacedKey(plugin, "moon_survival");
    }

    public static boolean isMoon(World world) {
        return world.getGenerator() instanceof MoonGenerator;
    }

    /** A player arrives from another world. */
    public void enter(Player player) {
        gravity(player);
        survival(player);
    }

    void survival(Player player) {
        player.setGameMode(GameMode.SURVIVAL);
        player.getPersistentDataContainer().set(this.survivalKey, PersistentDataType.BOOLEAN, true);
    }

    static void gravity(Player player) {
        for (PotionEffectType type : GRAVITY) {
            player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, GRAVITY_AMPLIFIER));
        }
    }

    /** Players who logged out on the creative moon are switched once; later {@code /gm} by staff stays. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!isMoon(player.getWorld())) return;
        gravity(player);
        if (!player.getPersistentDataContainer().has(this.survivalKey)) survival(player);
    }

    /** Dying removes the effects. */
    @EventHandler
    public void onRespawn(PlayerPostRespawnEvent event) {
        Player player = event.getPlayer();
        if (isMoon(player.getWorld())) gravity(player);
    }

    /** Milk (moon cows!) must not switch the gravity off. */
    @EventHandler(ignoreCancelled = true)
    public void onMilk(EntityPotionEffectEvent event) {
        if (event.getCause() != EntityPotionEffectEvent.Cause.MILK) return;
        if (!(event.getEntity() instanceof Player player) || !isMoon(player.getWorld())) return;
        PotionEffect old = event.getOldEffect();
        if (old != null && old.isInfinite() && GRAVITY.contains(old.getType())) event.setCancelled(true);
    }
}
