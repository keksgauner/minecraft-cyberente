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
package de.datenente.cyberente.flags;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * The flag item: a banner with the look of the design and the flag data in its
 * PersistentDataContainer. Only this class knows the keys.
 *
 * <p>The plugin recognizes the item by {@code flag_design}. Material, name and lore are display
 * only: a renamed item keeps working, a normal banner never becomes a flag.
 */
public final class FlagItem {

    /** Data stored in the item. */
    public record Data(String design, double scale) {}

    /** Sizes for commands, in blocks per pixel. */
    public enum Size {
        KLEIN(0.13),
        MITTEL(0.2),
        GROSS(0.3);

        public static final Size DEFAULT = MITTEL;
        public static final List<String> NAMES =
                Arrays.stream(values()).map(Size::label).toList();

        final double scale;

        Size(double scale) {
            this.scale = scale;
        }

        public double scale() {
            return this.scale;
        }

        public String label() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Optional<Size> parse(String input) {
            String name = input.toLowerCase(Locale.ROOT).replace("ß", "ss");
            return Arrays.stream(values())
                    .filter(size -> size.label().equals(name))
                    .findFirst();
        }
    }

    static final int VERSION = 1;

    final NamespacedKey designKey;
    final NamespacedKey scaleKey;
    final NamespacedKey versionKey;

    public FlagItem(Plugin plugin) {
        this.designKey = new NamespacedKey(plugin, "flag_design");
        this.scaleKey = new NamespacedKey(plugin, "flag_scale");
        this.versionKey = new NamespacedKey(plugin, "flag_version");
    }

    public ItemStack create(FlagDesign design, double scale, int amount) {
        ItemStack item = new ItemStack(design.bannerMaterial(), amount);
        item.editMeta(BannerMeta.class, meta -> {
            meta.setPatterns(design.bannerPatterns());
            describe(meta, design.name(), sizeText(design.width() * scale, design.height() * scale));
            write(meta.getPersistentDataContainer(), design.id(), scale);
        });
        // The banner patterns are the look, no need to list them in the tooltip
        item.setData(
                DataComponentTypes.TOOLTIP_DISPLAY,
                TooltipDisplay.tooltipDisplay()
                        .addHiddenComponents(DataComponentTypes.BANNER_PATTERNS)
                        .build());
        return item;
    }

    /** Item for a flag whose design was removed from flags.json: keeps the data, plain look. */
    public ItemStack createUnknown(String designId, double scale) {
        ItemStack item = new ItemStack(Material.WHITE_BANNER);
        item.editMeta(meta -> {
            describe(meta, designId, "?");
            write(meta.getPersistentDataContainer(), designId, scale);
        });
        return item;
    }

    public Optional<Data> read(@Nullable ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return Optional.empty();
        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        String design = container.get(this.designKey, PersistentDataType.STRING);
        if (design == null) return Optional.empty();
        Double scale = container.get(this.scaleKey, PersistentDataType.DOUBLE);
        return Optional.of(new Data(design, scale == null ? Size.DEFAULT.scale() : scale));
    }

    public boolean isFlag(@Nullable ItemStack item) {
        return read(item).isPresent();
    }

    void write(PersistentDataContainer container, String design, double scale) {
        container.set(this.designKey, PersistentDataType.STRING, design);
        container.set(this.scaleKey, PersistentDataType.DOUBLE, scale);
        container.set(this.versionKey, PersistentDataType.INTEGER, VERSION);
    }

    static void describe(org.bukkit.inventory.meta.ItemMeta meta, String name, String size) {
        meta.displayName(
                Component.text("Flagge: " + name, NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
        meta.lore(List.of(
                Component.text("Größe: " + size, NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                Component.text("Rechtsklick auf die Spitze eines Fahnenmasts", NamedTextColor.DARK_GRAY)
                        .decoration(TextDecoration.ITALIC, false)));
    }

    /** {@code 3 × 1,8 Blöcke} */
    public static String sizeText(double width, double height) {
        return number(width) + " × " + number(height) + " Blöcke";
    }

    static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.GERMANY, "%.1f", rounded);
    }

    /** Size name for a scale, or the scale itself. */
    public static String sizeName(double scale) {
        for (Size size : Size.values()) {
            if (Math.abs(size.scale() - scale) < 1e-6) return size.label();
        }
        return String.valueOf(scale);
    }
}
