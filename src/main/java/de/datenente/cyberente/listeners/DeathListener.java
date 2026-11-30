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

import de.datenente.cyberente.configuration.FileConfig;
import de.datenente.cyberente.configuration.mappings.PlayerInventoryObject;
import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.serialization.NbtInventory;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Skull;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

public class DeathListener implements Listener {

    final Plugin plugin;
    final Databases databases;

    // Events of different players can run on different region threads (Folia)
    final Map<UUID, OpenedDeathInventory> openedDeathInventories = new ConcurrentHashMap<>();

    record OpenedDeathInventory(Block block, Inventory inventory) {}

    public DeathListener(Plugin plugin, Databases databases) {
        this.plugin = plugin;
        this.databases = databases;
    }

    @EventHandler
    public void onDeathLocation(PlayerDeathEvent deathEvent) {
        Player player = deathEvent.getEntity();
        Location deathLocation = player.getLocation();

        Message.send(
                player,
                "<gray>Du bist bei <white>X: {0} Y: {1} Z: {2} <gray>gestorben.",
                deathLocation.getBlockX(),
                deathLocation.getBlockY(),
                deathLocation.getBlockZ());
    }

    @EventHandler
    public void onDeathDatabase(PlayerDeathEvent deathEvent) {
        Player player = deathEvent.getEntity();

        // Async, failures are logged by the repository
        this.databases.getPlayerDatabase().incrementDeaths(player.getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDeathSkull(PlayerDeathEvent deathEvent) {
        // keepInventory: the player keeps the items, there is nothing to put into a skull
        if (deathEvent.getKeepInventory()) return;

        Player player = deathEvent.getEntity();
        Block deathBlock = findFreeBlock(player.getLocation());
        if (deathBlock == null) return; // No space for a skull, items drop normally

        deathBlock.setType(Material.PLAYER_HEAD);
        BlockState state = deathBlock.getState();
        if (!(state instanceof Skull skull)) {
            deathBlock.setType(Material.AIR);
            return;
        }
        skull.setProfile(ResolvableProfile.resolvableProfile(player.getPlayerProfile()));
        skull.update();

        List<ItemStack> drops = deathEvent.getDrops();
        String base64 = NbtInventory.itemStackArrayToBase64(drops.toArray(new ItemStack[0]));

        // Level + progress towards the next level (getExp() is 0..1, not points)
        boolean storeExp = !deathEvent.getKeepLevel();
        int level = storeExp ? player.getLevel() : 0;
        float exp = storeExp ? player.getExp() : 0f;

        FileConfig.setDeathSkull(this.plugin, deathBlock.getLocation(), base64, level, exp);

        drops.clear();
        if (storeExp) deathEvent.setDroppedExp(0);
    }

    /** First air block at or above the location, bounded by the world height. Null if there is none. */
    static Block findFreeBlock(Location location) {
        World world = location.getWorld();
        int x = location.getBlockX();
        int z = location.getBlockZ();
        int y = Math.max(location.getBlockY(), world.getMinHeight());

        for (; y < world.getMaxHeight(); y++) {
            Block block = world.getBlockAt(x, y, z);
            if (block.getType().isAir()) return block;
        }
        return null;
    }

    @EventHandler
    public void onSkullInteract(PlayerInteractEvent interactEvent) {
        if (interactEvent.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block clickedBlock = interactEvent.getClickedBlock();
        if (clickedBlock == null) return;
        if (clickedBlock.getType() != Material.PLAYER_HEAD) return;
        if (!(clickedBlock.getState() instanceof Skull)) return;

        Location skullLocation = clickedBlock.getLocation();
        // Opened skulls are blocked for others until the inventory is closed
        boolean opened = isOpened(clickedBlock);
        if (!opened && !FileConfig.hasDeathSkull(this.plugin, skullLocation)) return;

        interactEvent.setCancelled(true);

        if (opened) return;

        Player player = interactEvent.getPlayer();
        PlayerInventoryObject deathSkull = FileConfig.getDeathSkull(this.plugin, skullLocation);
        if (deathSkull == null) {
            Message.send(player, "<red>Es ist kein Inventar vorhanden!</red>");
            return;
        }
        ItemStack[] contents;
        try {
            contents = NbtInventory.itemStackArrayFromBase64(deathSkull.getBase64());
        } catch (IOException ex) {
            Message.send(player, "<red>Das Inventar konnte nicht geladen werden!</red>");
            return;
        }
        if (contents == null) return;

        Inventory deathInventory = Bukkit.createInventory(null, 9 * 6, Component.text("Letzte Items"));
        for (ItemStack item : contents) {
            if (item == null) continue;
            deathInventory.addItem(item);
        }

        InventoryView view = player.openInventory(deathInventory);
        if (view == null) return; // Open was cancelled, keep the death file

        this.openedDeathInventories.put(player.getUniqueId(), new OpenedDeathInventory(clickedBlock, deathInventory));

        // The file is kept until the inventory is closed: after a crash the items may exist twice
        // (in the player's inventory and in the skull), but they are never lost. Only the XP is
        // removed from the file now, it is given right away.
        int level = deathSkull.getLevel() == null ? 0 : deathSkull.getLevel();
        float progress = deathSkull.getXp() == null ? 0f : deathSkull.getXp();
        if (level > 0 || progress > 0f) {
            FileConfig.setDeathSkull(this.plugin, skullLocation, deathSkull.getBase64(), 0, 0f);
        }
        player.giveExp(totalExperience(level, progress));
    }

    boolean isOpened(Block block) {
        for (OpenedDeathInventory opened : this.openedDeathInventories.values()) {
            if (opened.block().equals(block)) return true;
        }
        return false;
    }

    @EventHandler
    public void onSkullInventoryClose(InventoryCloseEvent closeEvent) {
        UUID uuid = closeEvent.getPlayer().getUniqueId();
        OpenedDeathInventory opened = this.openedDeathInventories.get(uuid);
        if (opened == null || opened.inventory() != closeEvent.getInventory()) return;
        this.openedDeathInventories.remove(uuid);

        Block block = opened.block();
        Location dropLocation = block.getLocation();
        // Never lose the remaining items, even if the skull is gone
        for (ItemStack item : opened.inventory().getContents()) {
            if (item == null) continue;
            block.getWorld().dropItemNaturally(dropLocation, item);
        }

        // Only now everything is out of the skull, the file can go
        FileConfig.deleteDeathSkull(this.plugin, dropLocation);
        if (block.getState() instanceof Skull) {
            block.setType(Material.AIR);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onSkullBreak(BlockBreakEvent blockBreakEvent) {
        Block block = blockBreakEvent.getBlock();
        if (!isDeathSkull(block)) return;

        blockBreakEvent.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSkullExplode(EntityExplodeEvent explodeEvent) {
        explodeEvent.blockList().removeIf(this::isDeathSkull);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSkullBlockExplode(BlockExplodeEvent explodeEvent) {
        explodeEvent.blockList().removeIf(this::isDeathSkull);
    }

    boolean isDeathSkull(Block block) {
        if (block.getType() != Material.PLAYER_HEAD) return false;
        if (!(block.getState() instanceof Skull)) return false;
        return isOpened(block) || FileConfig.hasDeathSkull(this.plugin, block.getLocation());
    }

    /**
     * Plugin shutdown: the close event of still open death inventories would no longer reach this
     * listener (plugins are disabled before the players are kicked). Writes the remaining items into
     * the death skull file (the file still holds everything from the time it was opened, so items
     * already taken would otherwise exist twice); the skull block stays in place and can be opened
     * again after the restart. The XP was already given on open, so none is stored.
     */
    public void saveOpenInventories() {
        for (OpenedDeathInventory opened : this.openedDeathInventories.values()) {
            String base64 =
                    NbtInventory.itemStackArrayToBase64(opened.inventory().getContents());
            FileConfig.setDeathSkull(this.plugin, opened.block().getLocation(), base64, 0, 0f);
            opened.inventory().clear();
        }
        this.openedDeathInventories.clear();
    }

    /**
     * Experience points needed to reach the given level plus the given progress (0..1) of the next
     * level, using the vanilla formulas.
     */
    static int totalExperience(int level, float progress) {
        if (level < 0) level = 0;
        double base;
        if (level <= 16) {
            base = level * level + 6.0 * level;
        } else if (level <= 31) {
            base = 2.5 * level * level - 40.5 * level + 360;
        } else {
            base = 4.5 * level * level - 162.5 * level + 2220;
        }
        int toNext;
        if (level <= 15) {
            toNext = 2 * level + 7;
        } else if (level <= 30) {
            toNext = 5 * level - 38;
        } else {
            toNext = 9 * level - 158;
        }
        float clamped = Math.max(0f, Math.min(1f, progress));
        return (int) Math.round(base + clamped * toNext);
    }
}
