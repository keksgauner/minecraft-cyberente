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
package de.datenente.cyberente.recipes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/** The swapped recipes a player has crafted, stored in the player. Call on the player's thread. */
public final class RecipeDiscoveries {

    private static final String SEPARATOR = ":";

    /** One discovery: in {@code world} the recipe for {@code original} gives {@code result}. */
    record Discovery(String world, Material original, Material result) {

        String serialize() {
            return String.join(SEPARATOR, this.world, this.original.name(), this.result.name());
        }

        /** Empty for a broken entry or an item that no longer exists. */
        static Optional<Discovery> parse(String text) {
            String[] parts = text.split(SEPARATOR);
            if (parts.length != 3) return Optional.empty();
            Material original = Material.getMaterial(parts[1]);
            Material result = Material.getMaterial(parts[2]);
            if (original == null || result == null) return Optional.empty();
            return Optional.of(new Discovery(parts[0], original, result));
        }

        /** Whether the discovery still holds; after a reshuffle most do not. */
        boolean fits(RandomRecipeMapping mapping) {
            return mapping.result(this.original) == this.result;
        }
    }

    private final NamespacedKey key;

    public RecipeDiscoveries(Plugin plugin) {
        this.key = new NamespacedKey(plugin, "recipe_discoveries");
    }

    /** What the player found out in this world, oldest first; without outdated entries. */
    List<Discovery> of(Player player, String world, RandomRecipeMapping mapping) {
        return read(player).stream()
                .filter(discovery -> discovery.world().equals(world) && discovery.fits(mapping))
                .toList();
    }

    /** Remembers a craft; outdated entries of the same world are dropped. */
    void add(Player player, Discovery discovery, RandomRecipeMapping mapping) {
        List<Discovery> known = read(player);
        if (known.contains(discovery)) return;
        List<String> updated = with(known, discovery, mapping).stream()
                .map(Discovery::serialize)
                .toList();
        player.getPersistentDataContainer().set(this.key, PersistentDataType.LIST.strings(), updated);
    }

    static List<Discovery> with(List<Discovery> known, Discovery discovery, RandomRecipeMapping mapping) {
        List<Discovery> updated = new ArrayList<>(known);
        updated.removeIf(old -> old.world().equals(discovery.world()) && !old.fits(mapping));
        updated.add(discovery);
        return updated;
    }

    private List<Discovery> read(Player player) {
        List<String> stored = player.getPersistentDataContainer()
                .getOrDefault(this.key, PersistentDataType.LIST.strings(), List.of());
        return stored.stream().map(Discovery::parse).flatMap(Optional::stream).toList();
    }
}
