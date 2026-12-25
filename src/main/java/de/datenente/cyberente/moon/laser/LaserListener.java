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
package de.datenente.cyberente.moon.laser;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Placing, breaking and looking at lasers. */
public final class LaserListener implements Listener {

    private final MoonLasers lasers;
    private final LaserItem item;
    private final TaskScheduler scheduler;
    private final Messages messages;

    public LaserListener(MoonLasers lasers, LaserItem item, TaskScheduler scheduler, Messages messages) {
        this.lasers = lasers;
        this.item = item;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    // region Players
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!this.item.isLaser(event.getItemInHand())) return;
        Block block = event.getBlockPlaced();
        this.lasers.install(block);
        tellStatus(event.getPlayer(), block);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        if (!this.item.isLaser(block)) return;
        event.setDropItems(false);
        event.setExpToDrop(0);
        this.lasers.remove(block);
        if (event.getPlayer().getGameMode() != GameMode.CREATIVE) {
            block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), this.item.create());
        }
    }

    /** Shows the status instead of the furnace menu; placing blocks against it (sneaking) stays possible. */
    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || !this.item.isLaser(block)) return;
        event.setUseInteractedBlock(Event.Result.DENY);
        if (event.getHand() == EquipmentSlot.HAND && !event.getPlayer().isSneaking()) {
            tellStatus(event.getPlayer(), block);
        }
    }

    private void tellStatus(Player player, Block block) {
        switch (this.lasers.status(block)) {
            case READY -> this.messages.send(player, "laser.ready", MoonLasers.RANGE);
            case NO_MOON -> this.messages.send(player, "laser.no-moon");
            case NO_BASE -> this.messages.send(player, "laser.no-base");
            case NO_SKY -> this.messages.send(player, "laser.no-sky");
        }
    }
    // endregion

    // region World
    /** Explosions would drop a normal blast furnace. */
    @EventHandler(ignoreCancelled = true)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(this.item::isLaser);
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(this.item::isLaser);
    }

    @EventHandler
    public void onLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        for (BlockState state : chunk.getTileEntities(this.item::isLaser, false)) {
            // Entities can only be added once the chunk is completely loaded
            this.scheduler.runAtLater(
                    state.getLocation(),
                    () -> {
                        if (chunk.isLoaded() && this.item.isLaser(state.getBlock())) this.lasers.add(state.getBlock());
                    },
                    1L);
        }
    }

    @EventHandler
    public void onUnload(ChunkUnloadEvent event) {
        this.lasers.unload(event.getChunk());
    }
    // endregion
}
