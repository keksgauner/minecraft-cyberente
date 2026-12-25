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
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.vehicles.Ufo;
import de.datenente.cyberente.vehicles.UfoFleet;
import de.datenente.cyberente.vehicles.UfoItem;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.vehicle.VehicleEnterEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * What players do with UFOs ({@link Ufo}): using the item, starting the trip, getting in and out. A UFO exists only
 * while it has a pilot, like a car ({@link VehicleListener}).
 */
public class UfoListener implements Listener {

    private final Plugin plugin;
    private final UfoFleet fleet;
    private final UfoItem item;
    private final TaskScheduler scheduler;
    private final BedrockPlayers bedrockPlayers;
    private final Messages messages;

    public UfoListener(
            Plugin plugin,
            UfoFleet fleet,
            UfoItem item,
            TaskScheduler scheduler,
            BedrockPlayers bedrockPlayers,
            Messages messages) {
        this.plugin = plugin;
        this.fleet = fleet;
        this.item = item;
        this.scheduler = scheduler;
        this.bedrockPlayers = bedrockPlayers;
        this.messages = messages;
    }

    // region Item
    /** A right click with the item: the player sits in their UFO. */
    @EventHandler
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack used = event.getItem();
        if (!this.item.isUfo(used)) return;
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        this.fleet.launchFromItem(event.getPlayer());
    }

    /** The item is a nether star: it must not become a beacon. */
    @EventHandler
    public void onCraft(PrepareItemCraftEvent event) {
        for (ItemStack ingredient : event.getInventory().getMatrix()) {
            if (this.item.isUfo(ingredient)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** Lost the UFO by a quit, a crash or a restart: the item comes back. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        this.fleet.rejoin(player);
        if (this.bedrockPlayers.isBedrock(player)) return;
        // Java players must not see the stand-ins for Bedrock; on the region of each UFO, hiding touches its tracker
        for (Ufo ufo : this.fleet.all()) {
            this.scheduler.runOn(ufo.getSeat(), () -> player.hideEntity(this.plugin, ufo.getBedrockBody()), null);
        }
    }
    // endregion

    // region Flying
    /** The key for swapping hands starts the trip to the other world, or calls it off. */
    @EventHandler(ignoreCancelled = true)
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        Ufo ufo = pilotedBy(player);
        if (ufo == null) return;
        event.setCancelled(true);
        ufo.toggleTrip(player);
    }

    private @Nullable Ufo pilotedBy(Player player) {
        Entity vehicle = player.getVehicle();
        if (vehicle == null) return null;
        Ufo ufo = this.fleet.of(vehicle);
        return ufo == null || ufo.isPassengerSeat(vehicle) ? null : ufo;
    }

    /** The pilot got out (shift, teleport, death ...): the UFO becomes the item again. Passengers just get out. */
    @EventHandler
    public void onDismount(EntityDismountEvent event) {
        Ufo ufo = this.fleet.of(event.getDismounted());
        if (ufo == null || !(event.getEntity() instanceof Player rider)) return;
        if (ufo.isPassengerSeat(event.getDismounted())) {
            this.fleet.passengerLeft(ufo, rider);
            return;
        }
        // After the dismount has finished
        this.scheduler.runOn(ufo.getSeat(), () -> this.fleet.leave(ufo, rider), null);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        this.fleet.quit(player);
        Entity vehicle = player.getVehicle();
        Ufo ufo = vehicle == null ? null : this.fleet.of(vehicle);
        if (ufo == null) return;
        if (ufo.isPassengerSeat(vehicle)) {
            // Before the player is saved: they join again in the air
            this.fleet.passengerLeft(ufo, player);
        } else {
            // The item comes back when the pilot joins again
            this.fleet.dissolve(ufo);
        }
    }
    // endregion

    // region Seats
    /** A right click on a UFO (a seat or somebody in it) puts the player on a free passenger seat. */
    @EventHandler(ignoreCancelled = true)
    public void onSeatInteract(PlayerInteractEntityEvent event) {
        Entity clicked = event.getRightClicked();
        Ufo ufo = this.fleet.of(clicked);
        if (ufo == null && clicked instanceof Player rider && rider.getVehicle() != null) {
            ufo = this.fleet.of(rider.getVehicle());
        }
        if (ufo == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (player.isInsideVehicle()) return;
        this.messages.send(player, this.fleet.seat(player, ufo) ? "ufo.boarded" : "ufo.full");
    }

    /** Nobody else may get onto the seats (they are vehicles), and nothing may hurt or change them. */
    @EventHandler(ignoreCancelled = true)
    public void onSeatEnter(VehicleEnterEvent event) {
        if (this.fleet.of(event.getVehicle()) == null) return;
        if (!this.fleet.isBoarding(event.getEntered())) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSeatDamage(EntityDamageEvent event) {
        if (this.fleet.of(event.getEntity()) != null) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onStandInManipulate(PlayerArmorStandManipulateEvent event) {
        if (this.fleet.of(event.getRightClicked()) != null) event.setCancelled(true);
    }
    // endregion

    /** Loaded the resource pack: the player sees the pack models; declined or failed: the boxes again. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        Player player = event.getPlayer();
        if (this.bedrockPlayers.isBedrock(player)) return;
        Boolean packModel = switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> true;
            case DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED -> false;
            default -> null;
        };
        if (packModel == null) return;
        for (Ufo ufo : this.fleet.all()) {
            this.scheduler.runOn(ufo.getSeat(), () -> ufo.showTo(player, packModel), null);
        }
    }
}
