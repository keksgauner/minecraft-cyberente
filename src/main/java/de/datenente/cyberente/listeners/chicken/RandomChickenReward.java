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
package de.datenente.cyberente.listeners.chicken;

import de.datenente.cyberente.messages.Messages;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Random reward: a rabbit, a lightning effect, particles or a small structure with loot. */
public class RandomChickenReward implements ChickenReward {

    final Messages messages;

    public RandomChickenReward(Messages messages) {
        this.messages = messages;
    }

    /**
     * The structure is built next to the grown chicken, not around it (the chicken would suffocate
     * in the foundation): its center is this many blocks away on the X axis.
     */
    static final int STRUCTURE_OFFSET = 3;

    @Override
    public void grant(Location location) {
        World world = location.getWorld();
        int roll = ThreadLocalRandom.current().nextInt(5);

        switch (roll) {
            case 0 -> world.spawnEntity(location, EntityType.RABBIT);
            case 1 -> world.strikeLightningEffect(location);
            case 2 -> world.spawnParticle(Particle.EXPLOSION, location, 1);
            case 3 -> {
                // No free space: never overwrite blocks, fall back to the note particles
                if (!buildSpecialStructureWithLoot(world, location)) spawnNotes(world, location);
            }
            default -> spawnNotes(world, location);
        }
    }

    static void spawnNotes(World world, Location location) {
        world.spawnParticle(Particle.NOTE, location, 10, 0.5, 0.5, 0.5);
    }

    /**
     * Builds a 3x3x3 structure with a loot chest next to the given location.
     *
     * @return false (and changes nothing) if the space is not free
     */
    boolean buildSpecialStructureWithLoot(World world, Location origin) {
        Location base = origin.clone().getBlock().getLocation().add(STRUCTURE_OFFSET, 0, 0);
        if (!isFree(world, base)) return false;

        // Fundament 3x3
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                world.getBlockAt(base.clone().add(x, 0, z)).setType(Material.STONE_BRICKS);
            }
        }

        // Säulen
        world.getBlockAt(base.clone().add(-1, 1, -1)).setType(Material.COBBLESTONE_WALL);
        world.getBlockAt(base.clone().add(1, 1, -1)).setType(Material.COBBLESTONE_WALL);
        world.getBlockAt(base.clone().add(-1, 1, 1)).setType(Material.COBBLESTONE_WALL);
        world.getBlockAt(base.clone().add(1, 1, 1)).setType(Material.COBBLESTONE_WALL);

        // Dach
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                world.getBlockAt(base.clone().add(x, 2, z)).setType(Material.MOSSY_STONE_BRICKS);
            }
        }

        // Kiste mit Loot
        Block chestBlock = world.getBlockAt(base.clone().add(0, 1, 0));
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            chest.getInventory()
                    .addItem(
                            new ItemStack(Material.DIAMOND, 3),
                            new ItemStack(Material.GOLDEN_APPLE, 1),
                            new ItemStack(Material.EXPERIENCE_BOTTLE, 8),
                            createEpicLoot());
            chest.customName(this.messages.text("chicken.chest"));
            chest.update();
        }

        // Effekt
        world.spawnParticle(Particle.ENCHANT, base.clone().add(0.5, 1.5, 0.5), 30, 0.5, 0.5, 0.5);
        world.playSound(base, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
        return true;
    }

    /**
     * All 27 blocks of the structure must be air or replaceable (grass, flowers, snow ...) and owned
     * by the current region (Folia: the structure may reach into a neighbouring region).
     */
    static boolean isFree(World world, Location base) {
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = -1; z <= 1; z++) {
                    Location location = base.clone().add(x, y, z);
                    if (!Bukkit.isOwnedByCurrentRegion(location)) return false;
                    Material type = world.getBlockAt(location).getType();
                    if (!type.isAir() && !Tag.REPLACEABLE.isTagged(type)) return false;
                }
            }
        }
        return true;
    }

    ItemStack createEpicLoot() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta meta = sword.getItemMeta();
        if (meta != null) {
            meta.displayName(this.messages.text("chicken.sword.name"));
            meta.lore(this.messages.lines("chicken.sword.lore"));
            meta.addEnchant(Enchantment.SHARPNESS, 5, true);
            meta.addEnchant(Enchantment.UNBREAKING, 3, true);
            sword.setItemMeta(meta);
        }
        return sword;
    }
}
