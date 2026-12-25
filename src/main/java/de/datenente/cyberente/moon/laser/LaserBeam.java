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

import de.datenente.cyberente.scheduler.TaskScheduler;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The shot: a red beam for Java players (block displays) and particles, which Bedrock players see too. */
final class LaserBeam {

    static final long VISIBLE_TICKS = 12L;

    private static final float CORE_WIDTH = 0.12f;
    private static final float GLOW_WIDTH = 0.34f;
    private static final float VIEW_RANGE = 4f;
    private static final double PARTICLE_SPACING = 1.5;
    private static final Particle.DustOptions DUST = new Particle.DustOptions(Color.fromRGB(0xFF2020), 1.6f);

    private LaserBeam() {}

    /** On the region of {@code from}. */
    static void show(Location from, Location to, TaskScheduler scheduler) {
        Vector way = to.toVector().subtract(from.toVector());
        float length = (float) way.length();
        Quaternionf rotation = LaserHead.rotationTo(way.toVector3f().normalize());
        spawn(from, rotation, length, Material.REDSTONE_BLOCK, CORE_WIDTH, scheduler);
        spawn(from, rotation, length, Material.RED_STAINED_GLASS, GLOW_WIDTH, scheduler);

        Vector step = way.clone().normalize().multiply(PARTICLE_SPACING);
        Location point = from.clone();
        for (double done = 0; done < length; done += PARTICLE_SPACING) {
            from.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, DUST, true);
            point.add(step);
        }
    }

    private static void spawn(
            Location from,
            Quaternionf rotation,
            float length,
            Material material,
            float width,
            TaskScheduler scheduler) {
        BlockDisplay beam = from.getWorld().spawn(from, BlockDisplay.class, display -> {
            display.setBlock(material.createBlockData());
            display.setTransformation(LaserHead.bar(rotation, new Vector3f(-width / 2, 0, -width / 2), width, length));
            display.setBrightness(new Display.Brightness(15, 15));
            display.setViewRange(VIEW_RANGE);
            display.setPersistent(false);
        });
        scheduler.runOnLater(beam, beam::remove, null, VISIBLE_TICKS);
    }
}
