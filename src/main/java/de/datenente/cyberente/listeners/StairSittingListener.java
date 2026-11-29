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
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Location;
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
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.plugin.Plugin;

public class StairSittingListener implements Listener {

    final Plugin plugin;
    final ServerPlatform platform;
    final FixedMetadataValue stairsValue;

    public StairSittingListener(Plugin plugin, ServerPlatform platform) {
        this.plugin = plugin;
        this.platform = platform;
        this.stairsValue = new FixedMetadataValue(plugin, Boolean.TRUE);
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
                if (entity instanceof Pig pig && pig.hasMetadata("stair")) {
                    pig.remove();
                }
            }
        }
    }

    public void setPlayerSitting(Player player, Location location) {
        Pig seat = location.getWorld().spawn(location, Pig.class);
        seat.setInvisible(true);
        seat.setGravity(false);
        seat.setInvulnerable(true);
        seat.setAI(false);
        seat.setPersistent(false);
        seat.setMetadata("stair", this.stairsValue);
        seat.addPassenger(player);
    }

    @EventHandler
    public void onClickStair(PlayerInteractEvent playerInteractEvent) {
        if (playerInteractEvent.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block clickedBlock = playerInteractEvent.getClickedBlock();
        if (clickedBlock == null || !clickedBlock.getType().name().endsWith("STAIRS")) return;

        // Check ob ein schild an der seite ist
        List<Block> potentialSigns = List.of(
                // X
                clickedBlock.getLocation().add(1, 0, 0).getBlock(),
                clickedBlock.getLocation().add(-1, 0, 0).getBlock(),
                // Z
                clickedBlock.getLocation().add(0, 0, 1).getBlock(),
                clickedBlock.getLocation().add(0, 0, -1).getBlock());

        boolean isSign = false;
        for (Block block : potentialSigns) {
            if (block.getType().name().endsWith("SIGN")) {
                isSign = true;
            }
        }
        if (!isSign) return;

        Player player = playerInteractEvent.getPlayer();
        // Already sitting (or riding something else): no second seat
        if (player.isInsideVehicle()) return;
        if (!(clickedBlock.getBlockData() instanceof Stairs stairs)) return;

        Location sitLocation = clickedBlock.getLocation().add(0.5D, -0.4D, 0.5D);

        BlockFace[] blockFaces = {BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};

        for (BlockFace blockFace : blockFaces) {
            if (stairs.getFacing() == blockFace) {
                // Setze den Yaw basierend auf der Ausrichtung der Treppe
                // Kenne aber auch kein besseren weg
                float[] yawValues = {0, 90, 180, 270};
                for (int i = 0; i < blockFaces.length; i++) {
                    if (stairs.getFacing() == blockFaces[i]) {
                        sitLocation.setYaw(yawValues[i]);
                        break;
                    }
                }
                setPlayerSitting(player, sitLocation);
            }
        }
    }

    @EventHandler
    public void onEntityDismount(EntityDismountEvent entityDismountEvent) {
        if (!(entityDismountEvent.getDismounted() instanceof Pig pig)) return;
        if (!pig.hasMetadata("stair")) return;
        pig.remove();
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        Entity vehicle = player.getVehicle();

        if (!(vehicle instanceof Pig pig)) return;
        if (!pig.hasMetadata("stair")) return;
        pig.remove();
    }
}
