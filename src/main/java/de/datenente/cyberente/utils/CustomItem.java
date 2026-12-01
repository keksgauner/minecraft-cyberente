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
package de.datenente.cyberente.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import lombok.Getter;
import lombok.Setter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.block.banner.Pattern;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFactory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.*;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

@Getter
@Setter
public class CustomItem {

    ItemStack itemStack;
    ItemFactory itemFactory;
    ItemMeta itemMeta;

    /**
     * Translates a MiniMessage formatted string into a Component.
     *
     * @param text the MiniMessage formatted string to translate
     * @return the translated Component
     */
    public static Component text(final String text) {
        return MiniMessage.miniMessage().deserialize(text);
    }

    public static CustomItem of(final Material material) {
        return new CustomItem(material);
    }

    public CustomItem(final Material material) {
        this.itemFactory = Bukkit.getItemFactory();
        this.itemStack = ItemStack.of(material);

        if (this.getItemStack().getItemMeta() == null) {
            this.itemMeta =
                    this.getItemFactory().getItemMeta(this.getItemStack().getType());
        } else {
            this.itemMeta = this.getItemStack().getItemMeta();
        }
    }

    public ItemStack asItemStack() {
        if (this.getItemStack().getType() == Material.AIR) {
            return this.getItemStack();
        }

        this.getItemStack().setItemMeta(this.getItemFactory().asMetaFor(this.getItemMeta(), this.getItemStack()));
        return this.getItemStack();
    }

    // region Name, lore and model
    public CustomItem displayName(final Component component) {
        this.getItemMeta().displayName(component);
        return this;
    }

    public CustomItem displayName(final String name) {
        this.displayName(text(name));
        return this;
    }

    public CustomItem lore(final Component... lore) {
        final List<Component> loreList = new ArrayList<>(Arrays.asList(lore));
        this.getItemMeta().lore(loreList);
        return this;
    }

    public CustomItem lore(final String... lore) {
        final List<Component> loreList = new ArrayList<>();
        Arrays.stream(lore).forEach(l -> loreList.add(text(l)));
        this.getItemMeta().lore(loreList);
        return this;
    }

    public CustomItem itemModel(final String key) {
        final String[] splitKey = key.split(":");
        if (splitKey.length == 2) {
            this.getItemMeta().setItemModel(new NamespacedKey(splitKey[0], splitKey[1]));
            return this;
        }
        throw new IllegalStateException("Invalid item model key: " + key);
    }

    public CustomItem itemModel(final NamespacedKey namespacedKey) {
        this.getItemMeta().setItemModel(namespacedKey);

        return this;
    }

    /**
     * Custom model data as a single float, the same value the old {@code setCustomModelData(int)}
     * wrote (resource packs select it with {@code minecraft:custom_model_data}, index 0).
     */
    public CustomItem customModelData(final float value) {
        final CustomModelDataComponent component = this.getItemMeta().getCustomModelDataComponent();
        component.setFloats(List.of(value));
        this.getItemMeta().setCustomModelDataComponent(component);
        return this;
    }
    // endregion

    // region Enchantments
    public CustomItem unbreakable(final boolean unbreakable) {
        this.getItemMeta().setUnbreakable(unbreakable);
        return this;
    }

    public CustomItem addEnchantment(final Enchantment enchantment, final int level) {
        this.getItemMeta().addEnchant(enchantment, level, false);
        return this;
    }

    public CustomItem addUnsafeEnchantment(final Enchantment enchantment, final int level) {
        this.getItemMeta().addEnchant(enchantment, level, true);
        return this;
    }

    public CustomItem removeEnchantment(final Enchantment enchantment) {
        this.getItemMeta().removeEnchant(enchantment);
        return this;
    }
    // endregion

    // region Head, amount and data
    public boolean isPlayerHead() {
        final ItemStack itemStack = this.getItemStack();
        return itemStack.getType() == Material.PLAYER_HEAD || itemStack.getType() == Material.PLAYER_WALL_HEAD;
    }

    public CustomItem owningPlayer(final OfflinePlayer player) {
        if (this.getItemMeta() instanceof final SkullMeta skullMeta) {
            skullMeta.setOwningPlayer(player);
            return this;
        }
        throw new IllegalStateException("Item is not a player head");
    }

    public CustomItem amount(final int size) {
        this.getItemStack().setAmount(size);
        return this;
    }

    public CustomItem persistentDataContainerString(String namespace, String key, String value) {
        return this.persistentDataContainerString(new NamespacedKey(namespace, key), value);
    }

    public CustomItem persistentDataContainerString(NamespacedKey namespaceKey, String value) {
        return this.persistentDataContainer(namespaceKey, PersistentDataType.STRING, value);
    }

    public <T, Z> CustomItem persistentDataContainer(
            String namespace, String key, PersistentDataType<T, Z> type, Z value) {
        return this.persistentDataContainer(new NamespacedKey(namespace, key), type, value);
    }

    public <T, Z> CustomItem persistentDataContainer(
            NamespacedKey namespaceKey, PersistentDataType<T, Z> type, Z value) {
        return this.persistentDataContainer(
                persistentDataContainer -> persistentDataContainer.set(namespaceKey, type, value));
    }

    public CustomItem persistentDataContainer(Consumer<PersistentDataContainer> consumer) {
        this.getItemStack().editPersistentDataContainer(consumer);
        return this;
    }
    // endregion

    // region Durability
    public CustomItem durability(final int durability) {
        if (this.getItemMeta() instanceof final Damageable damageable) {
            damageable.setDamage((short) durability);
            return this;
        }
        throw new IllegalStateException("Item is not damageable");
    }

    public CustomItem damage(final int damage) {
        if (this.getItemMeta() instanceof final Damageable damageable) {
            damageable.setDamage(damage);
            return this;
        }
        throw new IllegalStateException("Item is not damageable");
    }

    public CustomItem addDamage(final int damage) {
        if (this.getItemMeta() instanceof final Damageable damageable) {
            damageable.setDamage(damageable.getDamage() + damage);
            return this;
        }
        throw new IllegalStateException("Item is not damageable");
    }

    public CustomItem removeDamage(final int damage) {
        if (this.getItemMeta() instanceof final Damageable damageable) {
            damageable.setDamage(damageable.getDamage() - damage);
            return this;
        }
        throw new IllegalStateException("Item is not damageable");
    }
    // endregion

    // region Potions
    public CustomItem potionType(final PotionType potionType) {
        if (this.getItemMeta() instanceof final PotionMeta potionMeta) {
            potionMeta.setBasePotionType(potionType);
            return this;
        }
        throw new IllegalStateException("Item is not a potion");
    }

    public CustomItem addCustomPotionEffect(final PotionEffect potionEffect, final boolean overwrite) {
        if (this.getItemMeta() instanceof final PotionMeta potionMeta) {
            potionMeta.addCustomEffect(potionEffect, overwrite);
            return this;
        }
        throw new IllegalStateException("Item is not a potion");
    }

    public CustomItem removeCustomPotionEffect(PotionEffectType potionEffectType) {
        if (this.getItemMeta() instanceof final PotionMeta potionMeta) {
            potionMeta.removeCustomEffect(potionEffectType);
            return this;
        }
        throw new IllegalStateException("Item is not a potion");
    }

    public CustomItem clearCustomPotionEffects() {
        if (this.getItemMeta() instanceof final PotionMeta potionMeta) {
            potionMeta.clearCustomEffects();
            return this;
        }
        throw new IllegalStateException("Item is not a potion");
    }
    // endregion

    // region Item flags
    public CustomItem addItemFlags(final ItemFlag... itemFlags) {
        this.getItemMeta().addItemFlags(itemFlags);
        return this;
    }

    public CustomItem hasItemFlag(final ItemFlag itemFlag) {
        this.getItemMeta().hasItemFlag(itemFlag);
        return this;
    }
    // endregion

    // region Armor
    public boolean isLeatherArmor() {
        final Material material = this.getItemStack().getType();
        return (material == Material.LEATHER_HELMET
                || material == Material.LEATHER_CHESTPLATE
                || material == Material.LEATHER_LEGGINGS
                || material == Material.LEATHER_BOOTS);
    }

    public boolean isIronArmor() {
        final Material material = this.getItemStack().getType();
        return (material == Material.IRON_HELMET
                || material == Material.IRON_CHESTPLATE
                || material == Material.IRON_LEGGINGS
                || material == Material.IRON_BOOTS);
    }

    public boolean isGoldenArmor() {
        final Material material = this.getItemStack().getType();
        return (material == Material.GOLDEN_HELMET
                || material == Material.GOLDEN_CHESTPLATE
                || material == Material.GOLDEN_LEGGINGS
                || material == Material.GOLDEN_BOOTS);
    }

    public boolean isChainmailArmor() {
        final Material material = this.getItemStack().getType();
        return (material == Material.CHAINMAIL_HELMET
                || material == Material.CHAINMAIL_CHESTPLATE
                || material == Material.CHAINMAIL_LEGGINGS
                || material == Material.CHAINMAIL_BOOTS);
    }

    public boolean isDiamondArmor() {
        final Material material = this.getItemStack().getType();
        return (material == Material.DIAMOND_HELMET
                || material == Material.DIAMOND_CHESTPLATE
                || material == Material.DIAMOND_LEGGINGS
                || material == Material.DIAMOND_BOOTS);
    }

    public boolean isNetheriteArmor() {
        final Material material = this.getItemStack().getType();
        return (material == Material.NETHERITE_HELMET
                || material == Material.NETHERITE_CHESTPLATE
                || material == Material.NETHERITE_LEGGINGS
                || material == Material.NETHERITE_BOOTS);
    }

    public CustomItem armorColor(final Color color) {
        if (this.getItemMeta() instanceof LeatherArmorMeta leatherArmorMeta) {
            leatherArmorMeta.setColor(color);
            return this;
        }
        throw new IllegalStateException("Item is not leather armor");
    }

    public CustomItem resetArmorColor() {
        if (this.getItemMeta() instanceof final LeatherArmorMeta leatherArmorMeta) {
            leatherArmorMeta.setColor(this.getItemFactory().getDefaultLeatherColor());
            return this;
        }
        throw new IllegalStateException("Item is not leather armor");
    }
    // endregion

    // region Fireworks
    public CustomItem fireworkPower(final int power) {
        if (this.getItemMeta() instanceof final FireworkMeta fireworkMeta) {
            fireworkMeta.setPower(power);
            return this;
        }
        throw new IllegalStateException("Item is not a firework");
    }

    public CustomItem removeFireworkEffect(final int index) {
        if (this.getItemMeta() instanceof final FireworkMeta fireworkMeta) {
            fireworkMeta.removeEffect(index);
            return this;
        }
        throw new IllegalStateException("Item is not a firework");
    }

    public CustomItem addFireworkEffects(final FireworkEffect... effect) {
        if (this.getItemMeta() instanceof final FireworkMeta fireworkMeta) {
            fireworkMeta.addEffects(effect);
            return this;
        }
        throw new IllegalStateException("Item is not a firework");
    }

    public CustomItem chargeEffect(final FireworkEffect effect) {
        if (this.getItemMeta() instanceof final FireworkEffectMeta fireworkEffectMeta) {
            fireworkEffectMeta.setEffect(effect);
            return this;
        }
        throw new IllegalStateException("Item is not a firework effect");
    }
    // endregion

    // region Banners
    public CustomItem setBannerPattern(final int i, final Pattern pattern) {
        if (this.getItemMeta() instanceof BannerMeta bannerMeta) {
            bannerMeta.setPattern(i, pattern);
            return this;
        }
        throw new IllegalStateException("Item is not a banner");
    }

    public CustomItem setBannerPatterns(final List<Pattern> patterns) {
        if (this.getItemMeta() instanceof BannerMeta bannerMeta) {
            bannerMeta.setPatterns(patterns);
            return this;
        }
        throw new IllegalStateException("Item is not a banner");
    }

    public CustomItem removeBannerPattern(final int i) {
        if (this.getItemMeta() instanceof final BannerMeta bannerMeta) {
            bannerMeta.removePattern(i);
            return this;
        }
        throw new IllegalStateException("Item is not a banner");
    }

    public CustomItem addBannerPattern(final Pattern pattern) {
        if (this.getItemMeta() instanceof final BannerMeta bannerMeta) {
            bannerMeta.addPattern(pattern);
            return this;
        }
        throw new IllegalStateException("Item is not a banner");
    }

    public CustomItem addBannerPatterns(final Pattern... patterns) {
        if (this.getItemMeta() instanceof final BannerMeta bannerMeta) {
            for (Pattern pattern : patterns) {
                bannerMeta.addPattern(pattern);
            }
            return this;
        }
        throw new IllegalStateException("Item is not a banner");
    }
    // endregion

    // region Books
    public CustomItem addBookPage(final String... pages) {
        if (this.getItemMeta() instanceof final WritableBookMeta writableBookMeta) {
            writableBookMeta.addPage(pages);
            return this;
        }
        throw new IllegalStateException("Item is not a book");
    }

    public CustomItem bookAuthor(final String author) {
        if (this.getItemMeta() instanceof final BookMeta bookMeta) {
            bookMeta.setAuthor(author);
            return this;
        }
        throw new IllegalStateException("Item is not a book");
    }

    public CustomItem setBookPage(final int page, final String data) {
        if (this.getItemMeta() instanceof final WritableBookMeta writableBookMeta) {
            writableBookMeta.setPage(page, data);
            return this;
        }
        throw new IllegalStateException("Item is not a book");
    }

    public CustomItem bookTitle(final String title) {
        if (this.getItemMeta() instanceof final BookMeta bookMeta) {
            bookMeta.setTitle(title);
            return this;
        }
        throw new IllegalStateException("Item is not a book");
    }

    public CustomItem setBookPages(final String... pages) {
        if (this.getItemMeta() instanceof final WritableBookMeta writableBookMeta) {
            writableBookMeta.setPages(pages);
            return this;
        }
        throw new IllegalStateException("Item is not a book");
    }
    // endregion
}
