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

import de.datenente.cyberente.platform.ServerPlatform;
import de.datenente.cyberente.utils.Message;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.entity.boat.OakBoat;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

public class VehicleListener implements Listener {

    final Plugin plugin;
    final ServerPlatform platform;
    final FixedMetadataValue carValue;

    public VehicleListener(Plugin plugin, ServerPlatform platform) {
        this.plugin = plugin;
        this.platform = platform;
        this.carValue = new FixedMetadataValue(plugin, Boolean.TRUE);
    }

    public void clean() {
        if (!this.platform.supportsWorldEntityIteration()) {
            // Folia: world-wide entity access is not possible from one thread. The cars are
            // non-persistent, so they are discarded on chunk unload/shutdown instead of being saved.
            this.plugin.getLogger().info("Skipping car cleanup on Folia (entities are non-persistent).");
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity instanceof OakBoat boat && boat.hasMetadata("car")) {
                    boat.remove();
                }
            }
        }
    }

    public void spawnCar(Player player) {
        Location location = player.getLocation();
        Entity entity = location.getWorld().spawnEntity(location, EntityType.OAK_BOAT);
        if (!(entity instanceof Boat boat)) return;

        boat.setPersistent(false);
        boat.customName(Message.text("<red>Auto"));
        boat.setMetadata("car", this.carValue);
        boat.addPassenger(player);
    }

    @EventHandler
    public void onEntityDismount(EntityDismountEvent entityDismountEvent) {
        if (!(entityDismountEvent.getDismounted() instanceof OakBoat boat)) return;
        if (!boat.hasMetadata("car")) return;
        boat.remove();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Entity vehicle = player.getVehicle();

        if (!(vehicle instanceof OakBoat boat)) return;
        if (!boat.hasMetadata("car")) return;
        boat.remove();
    }

    @EventHandler
    public void onPlayerMove(PlayerMoveEvent playerMoveEvent) {
        Player player = playerMoveEvent.getPlayer();
        Location locationFrom = playerMoveEvent.getFrom();
        Location locationTo = playerMoveEvent.getTo();

        if (player.getVehicle() == null) return;
        if (!(player.getVehicle() instanceof OakBoat boat)) return;
        if (!boat.hasMetadata("car")) return;

        // TODO: I know this is not the best way to do this
        Vector playerDirection = player.getLocation().getDirection().normalize();
        Vector moveVector =
                locationTo.toVector().subtract(locationFrom.toVector()).normalize();

        double dot = playerDirection.dot(moveVector);
        Vector currentVelocity = boat.getVelocity();

        if (dot > 0.7) {
            boat.setVelocity(currentVelocity.add(playerDirection.multiply(0.3)));
        }

        double maxSpeed = 1.5;
        if (boat.getVelocity().length() > maxSpeed) {
            boat.setVelocity(boat.getVelocity().normalize().multiply(maxSpeed));
        }
    }
}
