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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Stairs;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Pig;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

/** Sitting on stairs that have a sign at one of their sides: an invisible pig is the seat. */
public class StairSittingListener implements Listener {

    /** Seat height relative to the stair block, so the player sits on the step. */
    static final double SEAT_HEIGHT = -0.4;

    static final BlockFace[] SIDES = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

    final Plugin plugin;
    final ServerPlatform platform;

    /** UUIDs of the seat pigs. Folia: seats are spawned and removed on different region threads. */
    final Set<UUID> seats = ConcurrentHashMap.newKeySet();

    public StairSittingListener(Plugin plugin, ServerPlatform platform) {
        this.plugin = plugin;
        this.platform = platform;
    }

    public void clean() {
        if (!this.platform.supportsWorldEntityIteration()) {
            // Folia: world-wide entity access is not possible from one thread. The seats are
            // non-persistent, so they are discarded on chunk unload/shutdown instead of being saved.
            this.plugin.getLogger().info("Skipping stair seat cleanup on Folia (entities are non-persistent).");
            return;
        }
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (isSeat(entity)) entity.remove();
            }
        }
        this.seats.clear();
    }

    boolean isSeat(Entity entity) {
        return entity instanceof Pig && this.seats.contains(entity.getUniqueId());
    }

    void removeSeat(Entity seat) {
        this.seats.remove(seat.getUniqueId());
        seat.remove();
    }

    public void setPlayerSitting(Player player, Location location) {
        Pig seat = location.getWorld().spawn(location, Pig.class, pig -> {
            pig.setInvisible(true);
            pig.setGravity(false);
            pig.setInvulnerable(true);
            pig.setAI(false);
            pig.setPersistent(false);
        });
        this.seats.add(seat.getUniqueId());
        seat.addPassenger(player);
    }

    @EventHandler
    public void onClickStair(PlayerInteractEvent playerInteractEvent) {
        if (playerInteractEvent.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block clickedBlock = playerInteractEvent.getClickedBlock();
        if (clickedBlock == null || !(clickedBlock.getBlockData() instanceof Stairs stairs)) return;
        if (!hasSignAtSide(clickedBlock)) return;

        Player player = playerInteractEvent.getPlayer();
        // Already sitting (or riding something else): no second seat
        if (player.isInsideVehicle()) return;

        Location sitLocation = clickedBlock.getLocation().add(0.5, SEAT_HEIGHT, 0.5);
        sitLocation.setYaw(yaw(stairs.getFacing()));
        setPlayerSitting(player, sitLocation);
    }

    /** A sign (standing, wall or hanging) next to the stair, north/east/south/west. */
    static boolean hasSignAtSide(Block stair) {
        for (BlockFace side : SIDES) {
            if (Tag.ALL_SIGNS.isTagged(stair.getRelative(side).getType())) return true;
        }
        return false;
    }

    /**
     * The player looks away from the high side of the stair (its facing): facing north means
     * looking south (yaw 0), east → west (90), south → north (180), west → east (270).
     */
    static float yaw(BlockFace facing) {
        return switch (facing) {
            case EAST -> 90f;
            case SOUTH -> 180f;
            case WEST -> 270f;
            default -> 0f;
        };
    }

    @EventHandler
    public void onEntityDismount(EntityDismountEvent entityDismountEvent) {
        Entity seat = entityDismountEvent.getDismounted();
        if (isSeat(seat)) removeSeat(seat);
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Entity vehicle = event.getPlayer().getVehicle();
        if (vehicle != null && isSeat(vehicle)) removeSeat(vehicle);
    }
}
