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
import de.datenente.cyberente.configuration.WorldsConfig;
import de.datenente.cyberente.configuration.mappings.PlayerInventoryObject;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.moon.MoonRules;
import de.datenente.cyberente.utils.serialization.NbtInventory;
import de.datenente.cyberente.utils.worlds.generators.MarsGenerator;
import de.datenente.cyberente.utils.worlds.generators.MoonGenerator;
import java.io.IOException;
import java.util.function.Function;
import java.util.logging.Level;
import org.bukkit.GameMode;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public class WorldChangeListener implements Listener {

    final Plugin plugin;
    final WorldsConfig worldsConfig;

    final MoonRules moonRules;
    final Messages messages;

    /** On a player whose inventory could not be saved: the world group of the items they still carry. */
    private final NamespacedKey keptGroupKey;

    private final Function<ItemStack[], String> serializer;

    public WorldChangeListener(Plugin plugin, WorldsConfig worldsConfig, MoonRules moonRules, Messages messages) {
        this(plugin, worldsConfig, moonRules, messages, NbtInventory::itemStackArrayToBase64);
    }

    /** With another serializer (tests: the NBT API only runs on a server). */
    WorldChangeListener(
            Plugin plugin,
            WorldsConfig worldsConfig,
            MoonRules moonRules,
            Messages messages,
            Function<ItemStack[], String> serializer) {
        this.keptGroupKey = new NamespacedKey(plugin, "kept_inventory_group");
        this.serializer = serializer;
        this.plugin = plugin;
        this.worldsConfig = worldsConfig;
        this.moonRules = moonRules;
        this.messages = messages;
    }

    @EventHandler
    public void onPerWorldInventory(PlayerChangedWorldEvent changedWorldEvent) {
        Player player = changedWorldEvent.getPlayer();

        World fromWorld = changedWorldEvent.getFrom(); // To Save
        World world = player.getWorld(); // To Load

        PersistentDataContainer data = player.getPersistentDataContainer();
        String keptGroup = data.get(this.keptGroupKey, PersistentDataType.STRING);
        String saveKey = keptGroup != null ? keptGroup : this.worldsConfig.getWorldGroupKey(fromWorld.getName());
        if (saveKey == null) {
            saveKey = "default";
        }
        String loadKey = this.worldsConfig.getWorldGroupKey(world.getName());
        if (loadKey == null) {
            loadKey = "default";
        }

        if (saveKey.equals(loadKey)) {
            data.remove(this.keptGroupKey);
            return;
        }

        Inventory inventory = player.getInventory();

        // Inventory speichern
        String base64 = this.serializer.apply(inventory.getContents());
        boolean saved = FileConfig.setWorldInventory(
                this.plugin, player.getUniqueId(), saveKey, base64, player.getLevel(), player.getExp());
        if (!saved) {
            // They keep the items; the next world change saves them for their real group
            data.set(this.keptGroupKey, PersistentDataType.STRING, saveKey);
            this.plugin
                    .getLogger()
                    .severe(player.getName() + " keeps the inventory of world group " + saveKey + " in " + loadKey);
            this.messages.send(player, "common.inventory-save-failed");
            return;
        }
        data.remove(this.keptGroupKey);

        // Inventory leeren
        inventory.clear();
        player.setLevel(0);
        player.setExp(0);

        // Inventory laden
        PlayerInventoryObject inventoryNew = FileConfig.getWorldInventory(this.plugin, player.getUniqueId(), loadKey);
        if (inventoryNew == null) {
            // First visit of this world group: starts with an empty inventory
            return;
        }

        ItemStack[] contents;
        try {
            contents = NbtInventory.itemStackArrayFromBase64(inventoryNew.getBase64());
        } catch (IOException ex) {
            this.plugin
                    .getLogger()
                    .log(
                            Level.WARNING,
                            "Inventory of " + player.getName() + " for world group " + loadKey + " could not be read",
                            ex);
            this.messages.send(player, "common.inventory-load-failed");
            return;
        }
        inventory.setContents(contents);
        // Older files may lack the XP fields
        player.setLevel(inventoryNew.getLevel() == null ? 0 : inventoryNew.getLevel());
        player.setExp(inventoryNew.getXp() == null ? 0f : inventoryNew.getXp());
    }

    @EventHandler
    public void onPerWorldMode(PlayerChangedWorldEvent changedWorldEvent) {
        Player player = changedWorldEvent.getPlayer();
        World fromWorld = changedWorldEvent.getFrom();
        World world = player.getWorld();

        // Reset player effects & gamemode
        if (fromWorld.getGenerator() instanceof MoonGenerator || fromWorld.getGenerator() instanceof MarsGenerator) {
            player.removePotionEffect(PotionEffectType.SLOW_FALLING);
            player.removePotionEffect(PotionEffectType.JUMP_BOOST);
            player.setGameMode(GameMode.SURVIVAL);
        }

        if (world.getGenerator() instanceof MoonGenerator) {
            this.moonRules.enter(player);
            this.messages.send(player, "worlds.welcome-moon");
            return;
        }

        if (world.getGenerator() instanceof MarsGenerator) {
            // player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, PotionEffect.INFINITE_DURATION, 0));
            player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, PotionEffect.INFINITE_DURATION, 1));
            player.setGameMode(GameMode.CREATIVE);

            this.messages.send(player, "worlds.welcome-mars");
            return;
        }
    }
}
