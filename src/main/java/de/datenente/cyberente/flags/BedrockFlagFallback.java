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
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Banner;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Player;

/**
 * Bedrock players (Geyser) do not see display entities. They get a fake wall banner with the
 * banner look of the design instead, one block next to the top of the mast in flag direction.
 * Only sent if that block is air, and only to Bedrock players. The banner waves on its own.
 *
 * <p>Call on the region thread of the flag (reads the block).
 */
public final class BedrockFlagFallback {

    final BedrockPlayers bedrockPlayers;

    public BedrockFlagFallback(BedrockPlayers bedrockPlayers) {
        this.bedrockPlayers = bedrockPlayers;
    }

    public boolean isBedrock(Player player) {
        return this.bedrockPlayers.isBedrock(player);
    }

    public void show(Player player, World world, FlagData data, FlagDesign design) {
        if (!player.isOnline() || player.getWorld() != world || !isBedrock(player)) return;
        Block block = bannerBlock(world, data);
        if (!block.getType().isAir()) return;

        BlockData bannerData = design.wallBannerMaterial().createBlockData();
        if (bannerData instanceof Directional directional) {
            // Facing the side the flag was placed from
            directional.setFacing(FlagData.yawToFace(data.yaw() + 90f));
        }
        Location location = block.getLocation();
        player.sendBlockChange(location, bannerData);
        BlockState state = bannerData.createBlockState();
        if (state instanceof Banner banner) {
            // Geyser-Spigot reads the base color from the real block (air here): without this layer
            // Bedrock would draw the banner on a black base
            List<Pattern> patterns = new ArrayList<>(design.bannerPatterns().size() + 1);
            patterns.add(new Pattern(design.bannerBase(), PatternType.BASE));
            patterns.addAll(design.bannerPatterns());
            banner.setPatterns(patterns);
            player.sendBlockUpdate(location, banner);
        }
    }

    /** Sends the real block again. */
    public void hide(Player player, World world, FlagData data) {
        if (!player.isOnline() || player.getWorld() != world || !isBedrock(player)) return;
        Block block = bannerBlock(world, data);
        player.sendBlockChange(block.getLocation(), block.getBlockData());
    }

    static Block bannerBlock(World world, FlagData data) {
        BlockFace direction = data.direction();
        return world.getBlockAt(data.x(), data.y(), data.z()).getRelative(direction);
    }
}
