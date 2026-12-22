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
package de.datenente.cyberente.moon;

import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.CustomItem;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The glass helmet of a moon cow. Clients do not draw equipment on cows, so a glass block display rides along and is
 * drawn around the head; it follows the cow's body through its transformation (a new entity yaw every tick would jerk).
 *
 * <p>Bedrock players see no displays: for them an invisible armor stand wears {@code cyberente:cow_helmet} from the
 * resource pack.
 *
 * <p>Runs on the display's own scheduler and removes itself when the cow is gone. Not persistent: {@link MoonCows} puts
 * it on again when the cow is loaded.
 */
final class CowHelmet implements Consumer<TaskHandle> {

    static final String ITEM_MODEL = "cyberente:cow_helmet";

    static final float SIZE = 0.8f;

    /** Center of an adult cow's head: above the ground and in front of the cow's center. */
    static final float HEAD_HEIGHT = 1.25f;

    static final float HEAD_FORWARD = 0.69f;

    /** Where passengers of an adult cow ride (vanilla). */
    static final float PASSENGER_HEIGHT = 1.36875f;

    static final long PERIOD_TICKS = 2;

    static final int INTERPOLATION_TICKS = 3;

    /** Runs between two looks for Bedrock players who do not see the stand yet (5 s). */
    static final int SHOW_EVERY_RUNS = 50;

    /** Smaller turns are not worth a packet. */
    static final float MIN_TURN = 1f;

    final Plugin plugin;
    final BedrockPlayers bedrockPlayers;
    final BlockDisplay glass;
    final ArmorStand bedrockBody;

    float shownYaw;
    int runs;

    CowHelmet(Plugin plugin, BedrockPlayers bedrockPlayers, BlockDisplay glass, ArmorStand bedrockBody, float yaw) {
        this.plugin = plugin;
        this.bedrockPlayers = bedrockPlayers;
        this.glass = glass;
        this.bedrockBody = bedrockBody;
        this.shownYaw = yaw;
    }

    /** Puts a helmet on an adult cow. On the cow's region. */
    static void putOn(Cow cow, Plugin plugin, TaskScheduler scheduler, BedrockPlayers bedrockPlayers) {
        float yaw = cow.getBodyYaw();
        Location location = cow.getLocation();
        location.setYaw(0f);
        location.setPitch(0f);
        BlockDisplay glass = cow.getWorld().spawn(location, BlockDisplay.class, display -> {
            display.setBlock(Material.GLASS.createBlockData());
            display.setTransformation(transformation(yaw));
            display.setInterpolationDuration(INTERPOLATION_TICKS);
            display.setPersistent(false);
        });
        ArmorStand stand = cow.getWorld().spawn(location, ArmorStand.class, body -> {
            body.setVisibleByDefault(false);
            body.setInvisible(true);
            body.setMarker(true);
            body.setInvulnerable(true);
            body.setSilent(true);
            body.setGravity(false);
            body.setPersistent(false);
            body.setRotation(yaw, 0f);
            body.getEquipment()
                    .setItem(
                            EquipmentSlot.HEAD,
                            CustomItem.of(Material.PAPER).itemModel(ITEM_MODEL).asItemStack());
        });
        cow.addPassenger(glass);
        cow.addPassenger(stand);
        CowHelmet helmet = new CowHelmet(plugin, bedrockPlayers, glass, stand, yaw);
        helmet.showToBedrockPlayers();
        scheduler.runOnTimer(glass, helmet, null, PERIOD_TICKS, PERIOD_TICKS);
    }

    static boolean isWornBy(Cow cow) {
        return cow.getPassengers().stream().anyMatch(BlockDisplay.class::isInstance);
    }

    @Override
    public void accept(TaskHandle task) {
        if (!(this.glass.getVehicle() instanceof Cow cow)) {
            task.cancel();
            this.glass.remove();
            if (this.bedrockBody.isValid()) this.bedrockBody.remove();
            return;
        }
        if (++this.runs % SHOW_EVERY_RUNS == 0) showToBedrockPlayers();
        float yaw = cow.getBodyYaw();
        if (Math.abs(yaw - this.shownYaw) < MIN_TURN) return;
        this.shownYaw = yaw;
        this.glass.setInterpolationDelay(0);
        this.glass.setTransformation(transformation(yaw));
        if (this.bedrockBody.isValid()) this.bedrockBody.setRotation(yaw, 0f);
    }

    void showToBedrockPlayers() {
        if (!this.bedrockBody.isValid()) return;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (this.bedrockPlayers.isBedrock(player) && player.getWorld().equals(this.bedrockBody.getWorld())) {
                player.showEntity(this.plugin, this.bedrockBody);
            }
        }
    }

    /** The glass cube around the head of a cow looking in this direction (yaw 0 = +Z). */
    static Transformation transformation(float yaw) {
        Quaternionf rotation = new Quaternionf().rotationY((float) Math.toRadians(-yaw));
        // A block display spans (0,0,0)..(1,1,1): move its corner
        Vector3f corner =
                new Vector3f(-SIZE / 2f, HEAD_HEIGHT - PASSENGER_HEIGHT - SIZE / 2f, HEAD_FORWARD - SIZE / 2f);
        return new Transformation(rotation.transform(corner), rotation, new Vector3f(SIZE), new Quaternionf());
    }
}
