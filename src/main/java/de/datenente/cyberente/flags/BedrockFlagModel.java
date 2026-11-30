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

import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.utils.CustomItem;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * Bedrock players (Geyser) do not see display entities. For them an invisible marker armor stand
 * stands at the top of the mast and wears the item {@code cyberente:flag_<design>} (base item paper)
 * on its head. Geyser maps it to a Bedrock item with an attachable from the resource pack, which
 * draws the flag and lets it wave. The stand is not visible by default and only shown to Bedrock
 * players, Java players never see it.
 *
 * <p>Only designs bundled with the plugin are in the resource pack ({@link FlagDesigns#inResourcePack}).
 *
 * <p>Replaces fake wall banners: Geyser-Spigot reads the block of a block entity update from the real
 * world (air) and drops the banner data, Bedrock showed a black banner.
 *
 * <p>Call on the region thread of the flag.
 */
public final class BedrockFlagModel {

    /** Item model namespace and prefix of the flag items in the resource pack. */
    static final String ITEM_MODEL_PREFIX = "cyberente:flag_";
    /**
     * Blocks per flag pixel the geometry in the resource pack is built for ({@link FlagItem.Size#MITTEL},
     * {@code REFERENCE_SCALE} in the pack's {@code scripts/generate_flags.py}). Other sizes scale the stand.
     */
    static final double REFERENCE_SCALE = 0.2;

    /**
     * Distance of the cloth from the stand built into the pack geometry ({@code MAST_OFFSET} in
     * {@code scripts/generate_flags.py}), in blocks at entity scale 1.
     */
    static final double PACK_OFFSET = 0.15;

    static final double MIN_ENTITY_SCALE = 0.0625;
    static final double MAX_ENTITY_SCALE = 16.0;

    final Plugin plugin;
    final BedrockPlayers bedrockPlayers;

    public BedrockFlagModel(Plugin plugin, BedrockPlayers bedrockPlayers) {
        this.plugin = plugin;
        this.bedrockPlayers = bedrockPlayers;
    }

    public boolean isBedrock(Player player) {
        return this.bedrockPlayers.isBedrock(player);
    }

    /**
     * Spawns the stand at the anchor, facing the flag direction; shown to nobody yet. It is moved
     * along the flag direction so the cloth starts where it does for Java players: the pack geometry
     * has its own (scaled) distance from the stand built in. For a stretched flag the Bedrock model
     * is scaled evenly by its length.
     */
    ArmorStand spawn(World world, FlagData data, FlagDesign design) {
        ItemStack item = item(design);
        double entityScale = entityScale(data.scale());
        double shift = data.offset() - PACK_OFFSET * entityScale;
        Location location = data.anchor(world).add(data.directionX() * shift, 0, data.directionZ() * shift);
        location.setYaw(data.yaw());
        return world.spawn(location, ArmorStand.class, stand -> {
            stand.setVisibleByDefault(false);
            // Bedrock still draws the equipment of invisible armor stands
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setGravity(false);
            stand.setPersistent(false);
            stand.setBasePlate(false);
            stand.setRotation(data.yaw(), 0f);
            AttributeInstance scale = stand.getAttribute(Attribute.SCALE);
            if (scale != null) scale.setBaseValue(entityScale);
            stand.getEquipment().setItem(EquipmentSlot.HEAD, item);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (stand.canUseEquipmentSlot(slot)) {
                    stand.addEquipmentLock(slot, ArmorStand.LockType.ADDING_OR_CHANGING);
                    stand.addEquipmentLock(slot, ArmorStand.LockType.REMOVING_OR_CHANGING);
                }
            }
        });
    }

    /** Shows the stand to the player if they are a Bedrock player in the same world. */
    void show(Player player, ArmorStand stand) {
        if (!stand.isValid() || !player.isOnline() || player.getWorld() != stand.getWorld()) return;
        if (!isBedrock(player)) return;
        player.showEntity(this.plugin, stand);
    }

    static ItemStack item(FlagDesign design) {
        return CustomItem.of(Material.PAPER)
                .itemModel(ITEM_MODEL_PREFIX + design.id())
                .asItemStack();
    }

    /** Entity scale for a flag size: the pack geometry is built for {@link #REFERENCE_SCALE}. */
    static double entityScale(double blocksPerPixel) {
        return Math.clamp(blocksPerPixel / REFERENCE_SCALE, MIN_ENTITY_SCALE, MAX_ENTITY_SCALE);
    }
}
