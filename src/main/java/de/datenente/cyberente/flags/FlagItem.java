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

import de.datenente.cyberente.messages.Messages;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;
import net.kyori.adventure.text.Component;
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

    /**
     * Data stored in the item.
     *
     * @param scale blocks per pixel along the flag
     * @param scaleY blocks per pixel from top to bottom (equal to {@code scale} unless stretched)
     */
    public record Data(String design, double scale, double scaleY) {}

    /** Blocks per pixel along the flag ({@code x}) and from top to bottom ({@code y}). */
    public record Scale(double x, double y) {
        public static Scale uniform(double scale) {
            return new Scale(scale, scale);
        }
    }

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

    /** Custom sizes: smallest length of the flag in blocks. */
    public static final double MIN_LENGTH = 1.0;

    /** Custom heights ({@code 4x2}): smallest height of the flag in blocks. */
    public static final double MIN_HEIGHT = 0.5;

    /**
     * Largest custom size in blocks (config.json {@code flags.maxLength}, {@code flags.maxHeight}).
     *
     * @param maxLength largest length
     * @param maxHeight largest height of a stretched flag ({@code 4x2})
     */
    public record Limits(double maxLength, double maxHeight) {
        /** The limits up to 3.7.0, still the defaults. */
        public static final Limits DEFAULT = new Limits(8.0, 6.0);
    }

    static final int VERSION = 1;

    // region Size input
    /**
     * Blocks per pixel for a size input: a preset ({@code klein}, {@code mittel}, {@code groß}) or
     * the length of the flag in blocks ({@code 4}, {@code 2,5}, {@code 2.5}), from
     * {@link #MIN_LENGTH} to {@link Limits#maxLength}. Empty if the input is neither.
     *
     * @param width columns of the design, the height follows from its aspect ratio
     */
    public static OptionalDouble scale(String input, int width, Limits limits) {
        Optional<Size> preset = Size.parse(input);
        if (preset.isPresent()) return OptionalDouble.of(preset.get().scale());
        OptionalDouble length = number(input);
        if (length.isEmpty()) return OptionalDouble.empty();
        double value = length.getAsDouble();
        if (!(value >= MIN_LENGTH && value <= limits.maxLength())) return OptionalDouble.empty();
        return OptionalDouble.of(value / width);
    }

    /**
     * Scale for a size input with the default limits; see {@link #size(String, int, int, Limits)}.
     */
    public static Optional<Scale> size(String input, int width, int height) {
        return size(input, width, height, Limits.DEFAULT);
    }

    /**
     * Scale for a size input: everything {@link #scale(String, int, Limits)} accepts (the height follows the
     * aspect ratio), or length × height in blocks ({@code 4x2}, {@code 2,5x1,5}, {@code 4×2}): the
     * picture is stretched. Length from {@link #MIN_LENGTH} to {@link Limits#maxLength}, height from
     * {@link #MIN_HEIGHT} to {@link Limits#maxHeight}. Empty if the input is invalid.
     *
     * @param width columns of the design
     * @param height rows (pixels from top to bottom) of the design
     */
    public static Optional<Scale> size(String input, int width, int height, Limits limits) {
        String[] parts = input.toLowerCase(Locale.ROOT).split("[x\u00D7*]", -1);
        if (parts.length == 1) {
            OptionalDouble scale = scale(input, width, limits);
            return scale.isPresent() ? Optional.of(Scale.uniform(scale.getAsDouble())) : Optional.empty();
        }
        if (parts.length != 2) return Optional.empty();
        OptionalDouble length = number(parts[0].trim());
        OptionalDouble flagHeight = number(parts[1].trim());
        if (length.isEmpty() || flagHeight.isEmpty()) return Optional.empty();
        double x = length.getAsDouble();
        double y = flagHeight.getAsDouble();
        if (!(x >= MIN_LENGTH && x <= limits.maxLength()) || !(y >= MIN_HEIGHT && y <= limits.maxHeight())) {
            return Optional.empty();
        }
        return Optional.of(new Scale(x / width, y / height));
    }

    /** A number with a decimal comma or point; empty for anything else (also NaN and infinity). */
    static OptionalDouble number(String input) {
        double value;
        try {
            value = Double.parseDouble(input.replace(',', '.'));
        } catch (NumberFormatException ex) {
            return OptionalDouble.empty();
        }
        return Double.isFinite(value) ? OptionalDouble.of(value) : OptionalDouble.empty();
    }

    final NamespacedKey designKey;
    final NamespacedKey scaleKey;
    /** Only written for stretched flags; absent means the same as {@code flag_scale}. */
    final NamespacedKey scaleYKey;

    final NamespacedKey versionKey;
    // endregion

    // region Item data
    final Messages messages;

    public FlagItem(Plugin plugin, Messages messages) {
        this.designKey = new NamespacedKey(plugin, "flag_design");
        this.scaleKey = new NamespacedKey(plugin, "flag_scale");
        this.scaleYKey = new NamespacedKey(plugin, "flag_scale_y");
        this.versionKey = new NamespacedKey(plugin, "flag_version");
        this.messages = messages;
    }

    public ItemStack create(FlagDesign design, double scale, double scaleY, int amount) {
        ItemStack item = new ItemStack(design.bannerMaterial(), amount);
        item.editMeta(BannerMeta.class, meta -> {
            meta.setPatterns(design.bannerPatterns());
            describe(meta, design.name(), sizeText(this.messages, design.width() * scale, design.height() * scaleY));
            write(meta.getPersistentDataContainer(), design.id(), scale, scaleY);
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
    public ItemStack createUnknown(String designId, double scale, double scaleY) {
        ItemStack item = new ItemStack(Material.WHITE_BANNER);
        item.editMeta(meta -> {
            describe(meta, designId, "?");
            write(meta.getPersistentDataContainer(), designId, scale, scaleY);
        });
        return item;
    }

    public Optional<Data> read(@Nullable ItemStack item) {
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return Optional.empty();
        PersistentDataContainer container = item.getItemMeta().getPersistentDataContainer();
        String design = container.get(this.designKey, PersistentDataType.STRING);
        if (design == null) return Optional.empty();
        Double scale = container.get(this.scaleKey, PersistentDataType.DOUBLE);
        double x = scale == null ? Size.DEFAULT.scale() : scale;
        Double scaleY = container.get(this.scaleYKey, PersistentDataType.DOUBLE);
        return Optional.of(new Data(design, x, scaleY == null ? x : scaleY));
    }

    public boolean isFlag(@Nullable ItemStack item) {
        return read(item).isPresent();
    }

    void write(PersistentDataContainer container, String design, double scale, double scaleY) {
        container.set(this.designKey, PersistentDataType.STRING, design);
        container.set(this.scaleKey, PersistentDataType.DOUBLE, scale);
        // Items of equal flags stay stackable with old items: only stretched flags get the key
        if (isStretched(scale, scaleY)) {
            container.set(this.scaleYKey, PersistentDataType.DOUBLE, scaleY);
        } else {
            container.remove(this.scaleYKey);
        }
        container.set(this.versionKey, PersistentDataType.INTEGER, VERSION);
    }
    // endregion

    // region Texts
    void describe(org.bukkit.inventory.meta.ItemMeta meta, String name, String size) {
        meta.displayName(this.messages.text("flag.item.name", name).decoration(TextDecoration.ITALIC, false));
        List<Component> lore = new ArrayList<>();
        for (Component line : this.messages.lines("flag.item.lore", size)) {
            lore.add(line.decoration(TextDecoration.ITALIC, false));
        }
        meta.lore(lore);
    }

    /** {@code 3 × 1,8 Blöcke} (text from messages.json) */
    public static String sizeText(Messages messages, double width, double height) {
        return messages.raw("flag.size").replace("{0}", number(width)).replace("{1}", number(height));
    }

    public static String number(double value) {
        double rounded = Math.round(value * 10) / 10.0;
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        return String.format(Locale.GERMANY, "%.1f", rounded);
    }

    static boolean isStretched(double scale, double scaleY) {
        return Math.abs(scale - scaleY) > 1e-9;
    }

    /**
     * Preset name for a scale, otherwise the length in blocks ({@code 4 Blöcke}); for a stretched
     * flag length × height ({@code 4 × 2 Blöcke}).
     */
    public static String sizeName(Messages messages, double scale, double scaleY, int width, int height) {
        if (isStretched(scale, scaleY)) return sizeText(messages, width * scale, height * scaleY);
        return sizeName(messages, scale, width);
    }

    /** Preset name for a scale, otherwise the length in blocks ({@code 4 Blöcke}). */
    public static String sizeName(Messages messages, double scale, int width) {
        for (Size size : Size.values()) {
            if (Math.abs(size.scale() - scale) < 1e-6) return size.label();
        }
        return messages.raw("flag.length").replace("{0}", number(width * scale));
    }
    // endregion
}
