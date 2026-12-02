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

import de.datenente.cyberente.menu.MenuItem;
import de.datenente.cyberente.menu.QuickMenu;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.connection.PlayerGameConnection;
import io.papermc.paper.event.player.PlayerCustomClickEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Opens the quick menu from the quick actions dialog of the datapack (Java: quick actions key,
 * Bedrock: {@code /geyser quickactions}) and on right click with the {@link MenuItem}. The dialog
 * button sends the custom click {@link QuickMenu#OPEN_ACTION}.
 */
public class QuickMenuListener implements Listener {

    final TaskScheduler scheduler;
    final QuickMenu quickMenu;
    final MenuItem menuItem;

    public QuickMenuListener(TaskScheduler scheduler, QuickMenu quickMenu, MenuItem menuItem) {
        this.scheduler = scheduler;
        this.quickMenu = quickMenu;
        this.menuItem = menuItem;
    }

    @EventHandler
    public void onCustomClick(PlayerCustomClickEvent event) {
        if (!event.getIdentifier().equals(QuickMenu.OPEN_ACTION)) return;
        if (!(event.getCommonConnection() instanceof PlayerGameConnection connection)) return;
        Player player = connection.getPlayer();
        // The event thread is not documented; the menu is built on the player's thread
        this.scheduler.runOn(player, () -> openIfAllowed(player), null);
    }

    /**
     * Right click (air or block) or left click into the air with the menu item. Not
     * {@code ignoreCancelled}: Bukkit fires clicks into the air as already cancelled. Runs on the
     * player's thread.
     *
     * <p>The left click is for Bedrock players: the Bedrock client sends no right click into the air
     * for items without a use (like the clock), only the arm swing, which Paper reports as
     * {@link Action#LEFT_CLICK_AIR}. Left clicks on blocks still mine.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (!action.isRightClick() && action != Action.LEFT_CLICK_AIR) return;
        if (event.useItemInHand() == Event.Result.DENY) return;
        if (!this.menuItem.isMenuItem(event.getItem())) return;
        Player player = event.getPlayer();
        // One menu for both hands: the off hand only counts if the main hand holds no menu item
        boolean offHand = event.getHand() == EquipmentSlot.OFF_HAND;
        if (offHand && this.menuItem.isMenuItem(player.getInventory().getItemInMainHand())) return;
        // The menu instead of the block (door, chest …) or the item's own use
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
        openIfAllowed(player);
    }

    void openIfAllowed(Player player) {
        if (player.hasPermission(QuickMenu.PERMISSION)) this.quickMenu.open(player);
    }
}
