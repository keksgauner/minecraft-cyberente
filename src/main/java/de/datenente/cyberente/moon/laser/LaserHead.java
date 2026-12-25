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
package de.datenente.cyberente.moon.laser;

import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.platform.ResourcePackPlayers;
import de.datenente.cyberente.utils.CustomItem;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The gun that floats above a laser and turns like the book of an enchanting table. Java players with the resource pack
 * see its model, the others a few block displays; Bedrock players see an armor stand that wears the model.
 *
 * <p>Only touched on the laser's region. Not persistent: {@link MoonLasers} spawns it when the chunk is loaded.
 */
final class LaserHead {

    static final String ITEM_MODEL = "cyberente:laser_head";

    /** Middle of the head above the middle of the block. */
    static final double HEIGHT = 1.4;

    static final int TURN_TICKS = 5;

    private static final float TURN_DEGREES = 12f;
    private static final float BOB_HEIGHT = 0.08f;

    /** How fast the head moves up and down (radians per turn). */
    private static final double BOB_SPEED = 0.4;

    private static final float FULL_TURN = 360f;

    /** Turns the barrel stays on its target after aiming. */
    private static final int AIMED_RUNS = 6;

    /** Runs between two looks at who sees which model (5 s). */
    private static final int SHOW_EVERY_RUNS = 20;

    private static final Vector3f UP = new Vector3f(0, 1, 0);

    /** A block of the look without resource pack: its size and the height of its middle along the barrel. */
    private record Part(Material material, float width, float length, float middle) {}

    private static final List<Part> PARTS = List.of(
            new Part(Material.IRON_BLOCK, 0.5f, 0.3f, -0.2f),
            new Part(Material.GRAY_CONCRETE, 0.22f, 0.6f, 0.15f),
            new Part(Material.REDSTONE_BLOCK, 0.12f, 0.12f, 0.5f));

    private final Plugin plugin;
    private final ResourcePackPlayers packPlayers;
    private final BedrockPlayers bedrockPlayers;
    private final List<BlockDisplay> parts;
    private final ItemDisplay packModel;
    private final ArmorStand bedrockModel;
    private int runs;
    private int aimedRuns;

    LaserHead(Location block, Plugin plugin, ResourcePackPlayers packPlayers, BedrockPlayers bedrockPlayers) {
        this.plugin = plugin;
        this.packPlayers = packPlayers;
        this.bedrockPlayers = bedrockPlayers;
        World world = block.getWorld();
        Location middle = block.clone().add(0, HEIGHT, 0);
        ItemStack model = CustomItem.of(Material.PAPER).itemModel(ITEM_MODEL).asItemStack();
        this.parts = PARTS.stream()
                .map(part -> world.spawn(middle, BlockDisplay.class, display -> {
                    display.setBlock(part.material().createBlockData());
                    prepare(display);
                }))
                .toList();
        this.packModel = world.spawn(middle, ItemDisplay.class, display -> {
            display.setItemStack(model);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setVisibleByDefault(false);
            prepare(display);
        });
        // The model in the resource pack is drawn at the feet of the stand
        this.bedrockModel = world.spawn(middle, ArmorStand.class, stand -> {
            stand.setVisibleByDefault(false);
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setInvulnerable(true);
            stand.setGravity(false);
            stand.setPersistent(false);
            stand.getEquipment().setItem(EquipmentSlot.HEAD, model);
        });
        show(new Quaternionf(), 0f);
        showToPlayers();
    }

    private static void prepare(Display display) {
        display.setPersistent(false);
        display.setInterpolationDuration(TURN_TICKS);
        display.setBrightness(new Display.Brightness(12, 15));
    }

    /** The entity that owns the head's timer. */
    Entity anchor() {
        return this.packModel;
    }

    /** Every {@link #TURN_TICKS}. */
    void turn() {
        this.runs++;
        if (this.runs % SHOW_EVERY_RUNS == 0) showToPlayers();
        if (this.aimedRuns > 0) {
            this.aimedRuns--;
            return;
        }
        float yaw = this.runs * TURN_DEGREES % FULL_TURN;
        show(
                new Quaternionf().rotationY((float) Math.toRadians(yaw)),
                BOB_HEIGHT * (float) Math.sin(this.runs * BOB_SPEED));
        this.bedrockModel.setRotation(-yaw, 0f);
    }

    /** Points the barrel at a place and keeps it there for some turns. */
    void aim(Location target) {
        this.aimedRuns = AIMED_RUNS;
        show(rotationTo(muzzleDirection(target)), 0f);
    }

    private Vector3f muzzleDirection(Location target) {
        return target.toVector()
                .subtract(this.packModel.getLocation().toVector())
                .toVector3f()
                .normalize();
    }

    Location middle() {
        return this.packModel.getLocation();
    }

    static Quaternionf rotationTo(Vector3f direction) {
        return new Quaternionf().rotationTo(UP, direction);
    }

    private void show(Quaternionf rotation, float height) {
        this.packModel.setInterpolationDelay(0);
        this.packModel.setTransformation(
                new Transformation(new Vector3f(0, height, 0), rotation, new Vector3f(1), new Quaternionf()));
        for (int index = 0; index < this.parts.size(); index++) {
            Part part = PARTS.get(index);
            BlockDisplay display = this.parts.get(index);
            display.setInterpolationDelay(0);
            float half = part.width() / 2;
            Transformation bar = bar(
                    rotation,
                    new Vector3f(-half, part.middle() - part.length() / 2, -half),
                    part.width(),
                    part.length());
            bar.getTranslation().add(0, height, 0);
            display.setTransformation(bar);
        }
    }

    /** A block display as bar along the rotated up axis; {@code corner} is its lower corner before the rotation. */
    static Transformation bar(Quaternionf rotation, Vector3f corner, float width, float length) {
        return new Transformation(
                rotation.transform(new Vector3f(corner)),
                rotation,
                new Vector3f(width, length, width),
                new Quaternionf());
    }

    private void showToPlayers() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!player.getWorld().equals(this.packModel.getWorld())) continue;
            if (this.bedrockPlayers.isBedrock(player)) {
                player.showEntity(this.plugin, this.bedrockModel);
            } else if (this.packPlayers.hasPack(player)) {
                player.showEntity(this.plugin, this.packModel);
                this.parts.forEach(part -> player.hideEntity(this.plugin, part));
            }
        }
    }

    void remove() {
        Stream.concat(this.parts.stream(), Stream.of(this.packModel, this.bedrockModel))
                .filter(Entity::isValid)
                .forEach(Entity::remove);
    }
}
