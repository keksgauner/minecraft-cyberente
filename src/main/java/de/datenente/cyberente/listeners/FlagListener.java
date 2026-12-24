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

import com.destroystokyo.paper.event.inventory.PrepareResultEvent;
import de.datenente.cyberente.flags.FlagData;
import de.datenente.cyberente.flags.FlagDesign;
import de.datenente.cyberente.flags.FlagDesigns;
import de.datenente.cyberente.flags.FlagItem;
import de.datenente.cyberente.flags.FlagMasts;
import de.datenente.cyberente.flags.FlagMount;
import de.datenente.cyberente.flags.FlagRegistry;
import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.event.packet.PlayerChunkLoadEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Flags in the world: placing with the flag item, breaking by hand (left click on the hitbox),
 * info on right click, removal with the mast, and keeping flag items out of crafting and looms.
 */
public class FlagListener implements Listener {

    public static final String PERMISSION = "cyberente.flag";

    static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    final FlagRegistry registry;
    final FlagDesigns designs;
    final FlagItem flagItem;

    final Messages messages;

    public FlagListener(FlagRegistry registry, FlagDesigns designs, FlagItem flagItem, Messages messages) {
        this.registry = registry;
        this.designs = designs;
        this.flagItem = flagItem;
        this.messages = messages;
    }

    // region Placing
    /**
     * Right click with a flag item. Always cancelled, so the item is never placed as a normal
     * banner (or washed in a cauldron …). HIGH: protection plugins have denied the click by now.
     * Folia: on the player's region, which owns the clicked block.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        EquipmentSlot hand = event.getHand();
        Optional<FlagItem.Data> itemData = this.flagItem.read(event.getItem());
        if (hand == null || itemData.isEmpty()) return;

        // Denied by another plugin (protection): no flag either
        boolean wasDenied = event.useInteractedBlock() == Event.Result.DENY;
        event.setCancelled(true);
        Block block = event.getClickedBlock();
        if (wasDenied || block == null) return;

        Player player = event.getPlayer();
        if (!player.hasPermission(PERMISSION)) {
            this.messages.send(player, "flag.not-allowed");
            return;
        }
        Optional<FlagMount> mount = FlagMasts.mountFor(block, event.getBlockFace());
        if (mount.isEmpty()) {
            this.messages.send(player, "flag.no-mount", FlagMasts.MIN_HEIGHT);
            return;
        }
        Optional<FlagDesign> design = this.designs.get(itemData.get().design());
        if (design.isEmpty()) {
            this.messages.send(player, "flag.design-gone");
            return;
        }

        // Mast and pillar: across the player's view; wall: out of the clicked face
        float yaw = mount.get() == FlagMount.WALL
                ? FlagData.yawFor(event.getBlockFace())
                : FlagData.yawFor(player.getYaw(), player.isSneaking());
        FlagItem.Scale scale =
                new FlagItem.Scale(itemData.get().scale(), itemData.get().scaleY());
        FlagRegistry.PlaceResult result = this.registry.place(player, block, mount.get(), design.get(), scale, yaw);
        switch (result) {
            case PLACED -> {
                consumeOne(player, hand);
                block.getWorld().playSound(block.getLocation().add(0.5, 1, 0.5), Sound.BLOCK_WOOL_PLACE, 1f, 1f);
            }
            case OCCUPIED -> this.messages.send(player, "flag.occupied");
            case CHUNK_FULL -> this.messages.send(player, "flag.chunk-full");
            case BLOCKED -> this.messages.send(player, "flag.blocked");
            case NOT_LOADED -> this.messages.send(player, "flag.not-loaded");
        }
    }

    static void consumeOne(Player player, EquipmentSlot hand) {
        if (player.getGameMode() == GameMode.CREATIVE) return;
        ItemStack item = player.getInventory().getItem(hand);
        player.getInventory().setItem(hand, item.getAmount() > 1 ? item.subtract() : null);
    }

    /** In case a flag item gets placed as a banner some other way. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (this.flagItem.isFlag(event.getItemInHand())) event.setCancelled(true);
    }
    // endregion

    // region Hitbox
    /**
     * Left click on the hitbox breaks the flag, like a banner. Paper fires this event already
     * cancelled for entities that cannot be attacked (such as interactions), so cancelled events
     * are not ignored here.
     */
    @EventHandler(priority = EventPriority.LOW)
    public void onAttack(PrePlayerAttackEntityEvent event) {
        Optional<FlagData> flag = this.registry.byHitbox(event.getAttacked());
        if (flag.isEmpty()) return;
        event.setCancelled(true);
        breakByHand(event.getPlayer(), flag.get());
    }

    /** Fallback, in case only the damage event arrives for an interaction entity. */
    @EventHandler(priority = EventPriority.LOW)
    public void onDamage(EntityDamageByEntityEvent event) {
        Optional<FlagData> flag = this.registry.byHitbox(event.getEntity());
        if (flag.isEmpty()) return;
        event.setCancelled(true);
        if (event.getDamager() instanceof Player player) breakByHand(player, flag.get());
    }

    void breakByHand(Player player, FlagData flag) {
        // Only the first of several hits (or players) gets the item: remove() is atomic
        this.registry.remove(flag.id(), removalBy(player));
    }

    /** No item for players in creative mode. */
    static FlagRegistry.Removal removalBy(Player player) {
        return player.getGameMode() == GameMode.CREATIVE ? FlagRegistry.Removal.NO_DROP : FlagRegistry.Removal.DROP;
    }

    /** Right click on the hitbox: who set this flag. */
    @EventHandler(priority = EventPriority.LOW)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Optional<FlagData> flag = this.registry.byHitbox(event.getRightClicked());
        if (flag.isEmpty()) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        FlagData data = flag.get();
        String name = this.registry.design(data).map(FlagDesign::name).orElse(data.design());
        String size =
                this.registry.design(data).map(design -> sizeText(design, data)).orElse("?");
        this.messages.send(
                event.getPlayer(),
                "flag.info",
                name,
                size,
                data.createdByName(),
                data.created() == null ? "?" : data.created().format(DATE_FORMAT));
    }

    String sizeText(FlagDesign design, FlagData data) {
        return FlagItem.sizeText(this.messages, design.width() * data.scale(), design.height() * data.scaleY());
    }
    // endregion

    // region Mast
    /** MONITOR: protection plugins decide first whether the block may be broken. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        FlagRegistry.Removal removal = removalBy(event.getPlayer());
        this.registry.dependingOn(event.getBlock()).forEach(flag -> this.registry.remove(flag.id(), removal));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        this.registry
                .dependingOn(event.getBlock())
                .forEach(flag -> this.registry.remove(flag.id(), FlagRegistry.Removal.DROP_SILENTLY));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        removeExploded(event.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        removeExploded(event.blockList());
    }

    void removeExploded(List<Block> blocks) {
        for (Block block : blocks) {
            this.registry
                    .dependingOn(block)
                    .forEach(flag -> this.registry.remove(flag.id(), FlagRegistry.Removal.DROP_SILENTLY));
        }
    }

    /** A piston must not move the mast away from under its flag. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (movesFlagMast(event.getBlocks())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (movesFlagMast(event.getBlocks())) event.setCancelled(true);
    }

    boolean movesFlagMast(List<Block> blocks) {
        for (Block block : blocks) {
            if (!this.registry.dependingOn(block).isEmpty()) return true;
        }
        return false;
    }
    // endregion

    // region Crafting
    /** Flag items are no crafting ingredient (shield, banner copy …). */
    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (this.flagItem.isFlag(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** No new patterns on a flag item in the loom. */
    @EventHandler
    public void onPrepareResult(PrepareResultEvent event) {
        if (event.getInventory().getType() != InventoryType.LOOM) return;
        for (ItemStack item : event.getInventory().getContents()) {
            if (this.flagItem.isFlag(item)) {
                event.setResult(null);
                return;
            }
        }
    }
    // endregion

    // region Chunks
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent event) {
        this.registry.onChunkLoad(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerChunkLoad(PlayerChunkLoadEvent event) {
        this.registry.onPlayerChunkLoad(event.getPlayer(), event.getChunk());
    }
    // endregion
}
