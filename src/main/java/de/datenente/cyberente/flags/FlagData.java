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

import java.time.LocalDateTime;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.jspecify.annotations.Nullable;

/**
 * A placed flag, as stored in the database.
 *
 * @param id stable id of the flag (independent of the database id)
 * @param x block position of the top mast block
 * @param yaw direction the flag points to, in Minecraft yaw degrees (0 = south, 90 = west),
 *     always a multiple of 90
 * @param design id of the {@link FlagDesign}
 * @param scale blocks per pixel
 */
public record FlagData(
        UUID id,
        String world,
        int x,
        int y,
        int z,
        float yaw,
        String design,
        double scale,
        UUID createdBy,
        String createdByName,
        LocalDateTime created) {

    /** Position of a block in a world, used as map key. */
    public record BlockKey(String world, int x, int y, int z) {
        public static BlockKey of(Block block) {
            return new BlockKey(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
        }
    }

    /** A chunk in a world, used as map key. */
    public record ChunkKey(String world, int x, int z) {}

    public BlockKey mast() {
        return new BlockKey(this.world, this.x, this.y, this.z);
    }

    public ChunkKey chunk() {
        return new ChunkKey(this.world, this.x >> 4, this.z >> 4);
    }

    /** The top mast block, or null if the world is not loaded. */
    public @Nullable Location mastLocation() {
        World bukkitWorld = Bukkit.getWorld(this.world);
        return bukkitWorld == null ? null : new Location(bukkitWorld, this.x, this.y, this.z);
    }

    /** Center of the top face of the mast block: the origin of the flag model. */
    public Location anchor(World bukkitWorld) {
        return new Location(bukkitWorld, this.x + 0.5, this.y + 1.0, this.z + 0.5, 0f, 0f);
    }

    /** Direction of the flag as an angle for a rotation around the vertical axis (JOML rotateY). */
    public double baseAngle() {
        double radians = Math.toRadians(this.yaw);
        // Yaw direction is (-sin yaw, cos yaw); rotateY(a) turns +X into (cos a, -sin a)
        return Math.atan2(-Math.cos(radians), -Math.sin(radians));
    }

    /** The horizontal block face the flag points to. */
    public BlockFace direction() {
        return yawToFace(this.yaw);
    }

    /**
     * Direction of a new flag: across the player's view, so they look at the cloth. Right of the
     * player by default, left while sneaking. Snapped to the four directions.
     */
    public static float yawFor(float playerYaw, boolean left) {
        float snapped = Math.round(playerYaw / 90f) * 90f;
        float yaw = snapped + (left ? -90f : 90f);
        return ((yaw % 360f) + 360f) % 360f;
    }

    static BlockFace yawToFace(float yaw) {
        int quarter = Math.floorMod(Math.round(yaw / 90f), 4);
        return switch (quarter) {
            case 0 -> BlockFace.SOUTH;
            case 1 -> BlockFace.WEST;
            case 2 -> BlockFace.NORTH;
            default -> BlockFace.EAST;
        };
    }
}
