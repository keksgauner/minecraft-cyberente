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
package de.datenente.cyberente.listeners;

import de.datenente.cyberente.listeners.chicken.ChickenReward;
import de.datenente.cyberente.listeners.chicken.SummonMotion;
import de.datenente.cyberente.listeners.chicken.SummonStyle;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Plant a (cooked) chicken on farmland and summon a chicken from it: a baby chicken rises out of
 * the farmland, spins faster and faster inside a spiral of magic particles and then turns into an
 * adult chicken with a burst. Each summon has another {@link SummonStyle} (particles, sounds, motion), picked at
 * random and never the same twice in a row. What happens afterwards is decided by the {@link ChickenReward}
 * strategy. Only one summon per farmland block at a time, so chickens do not stack up.
 */
public class ChickenPlantListener implements Listener {

    /** Ticks between two animation steps. */
    static final long STEP_TICKS = 2L;
    /** Number of animation steps: 100 steps * 2 ticks = 10 seconds. */
    static final int SUMMON_STEPS = 100;
    /** Start and end height of the chicken relative to the top of the farmland. */
    static final double START_HEIGHT = -0.3;

    static final double HOVER_HEIGHT = 0.6;

    /** Particle counts of the burst, per particle of {@link SummonStyle#burst()}. */
    static final int[] BURST_COUNTS = {40, 15, 20};

    final TaskScheduler scheduler;
    final ChickenReward reward;
    final Messages messages;

    /** The summon styles to alternate between. */
    final List<SummonStyle> styles = SummonStyle.all();

    /** Index of the style of the last summon (-1: none yet); the next summon takes another one. */
    final AtomicInteger lastStyle = new AtomicInteger(-1);

    /** Farmland blocks with a running summon; events come from different region threads on Folia. */
    final Set<Spot> summoning = ConcurrentHashMap.newKeySet();

    /** A block in a world, without holding the world or chunk. */
    record Spot(UUID world, int x, int y, int z) {
        static Spot of(Block block) {
            return new Spot(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
        }
    }

    public ChickenPlantListener(TaskScheduler scheduler, ChickenReward reward, Messages messages) {
        this.scheduler = scheduler;
        this.reward = reward;
        this.messages = messages;
    }

    @EventHandler(ignoreCancelled = true)
    public void onChickenPlant(PlayerInteractEvent interactEvent) {
        if (interactEvent.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Block clickedBlock = interactEvent.getClickedBlock();
        if (clickedBlock == null || clickedBlock.getType() != Material.FARMLAND) return;

        ItemStack item = interactEvent.getItem();
        if (item == null) return;
        Material material = item.getType();
        if (material != Material.CHICKEN && material != Material.COOKED_CHICKEN) return;

        interactEvent.setCancelled(true);
        Player player = interactEvent.getPlayer();

        // One summon per block: no item is used up while another chicken is still rising here
        Spot spot = Spot.of(clickedBlock);
        if (!this.summoning.add(spot)) {
            this.messages.send(player, "chicken.busy");
            return;
        }

        // Center of the block above the farmland
        Location center = clickedBlock.getLocation().add(0.5, 1.0, 0.5);
        World world = center.getWorld();

        if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }

        SummonStyle style = nextStyle();
        world.spawnParticle(style.spiral().getFirst(), center, 10, 0.3, 0.5, 0.3, 0.02);
        world.playSound(center, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 0.8f);

        Chicken chicken = world.spawn(center.clone().add(0, START_HEIGHT, 0), Chicken.class, c -> {
            c.setBaby();
            c.setAgeLock(true);
            c.setAI(false);
            c.setSilent(true);
            c.setInvulnerable(true);
            c.setGravity(false);
            // Not saved while growing: if the chunk unloads, the summon task is retired and the
            // chicken would otherwise stay a floating, invulnerable baby forever
            c.setPersistent(false);
        });

        // Runs on the chicken's region; the task retires automatically if the chicken is removed
        SummonAnimation animation = new SummonAnimation(chicken, center, clickedBlock, style);
        Runnable release = () -> this.summoning.remove(spot);
        if (this.scheduler.runOnTimer(chicken, animation, release, 1L, STEP_TICKS) == null) release.run();
    }

    /** Another style than the last summon's (summons on different threads may rarely get the same one). */
    SummonStyle nextStyle() {
        int index = SummonMotion.otherIndex(this.styles.size(), this.lastStyle.get(), ThreadLocalRandom.current());
        this.lastStyle.set(index);
        return this.styles.get(index);
    }

    /** One step per {@link #STEP_TICKS}: rise, spin and draw the particle spiral. */
    final class SummonAnimation implements Consumer<TaskHandle> {
        final Chicken chicken;
        final Location center;
        final Block clickedBlock;
        final World world;
        final SummonStyle style;

        int step = 0;
        float yaw = 0f;

        SummonAnimation(Chicken chicken, Location center, Block clickedBlock, SummonStyle style) {
            this.style = style;
            this.chicken = chicken;
            this.center = center;
            this.clickedBlock = clickedBlock;
            this.world = center.getWorld();
        }

        @Override
        public void accept(TaskHandle handle) {
            if (this.step >= SUMMON_STEPS) {
                handle.cancel();
                summoned(this.chicken, this.center, this.clickedBlock, this.yaw, this.style);
                return;
            }

            double progress = (double) this.step / SUMMON_STEPS; // 0 .. 1

            // Rise slowly (straight, wobbling or hopping) and spin faster and faster
            SummonMotion motion = this.style.motion();
            double height = START_HEIGHT + (HOVER_HEIGHT - START_HEIGHT) * progress + motion.lift(progress);
            double[] sideways = motion.sideways(progress);
            this.yaw = (this.yaw + this.style.spin() * (6f + 30f * (float) progress)) % 360f;
            Location position = this.center.clone().add(sideways[0], height, sideways[1]);
            position.setYaw(this.yaw);
            this.chicken.teleportAsync(position);

            spiralParticles(position, progress);

            // A chime every second with rising pitch, the summoning sound half way
            if (this.step % 10 == 0) {
                this.world.playSound(position, this.style.tick(), 1f, 0.6f + 1.2f * (float) progress);
            }
            if (this.step == SUMMON_STEPS / 2) {
                this.world.playSound(position, this.style.halfway(), 1f, 1.2f);
            }

            this.step++;
        }

        /** The strands of a spiral around the chicken that get tighter towards the end. */
        void spiralParticles(Location position, double progress) {
            double radius = 0.9 - 0.5 * progress;
            double angle = this.style.spin() * this.step * 0.45;
            double spiralHeight = (this.step % 20) / 20.0 * 1.4;
            int strands = this.style.strands();

            for (int strand = 0; strand < strands; strand++) {
                double strandAngle = angle + strand * 2 * Math.PI / strands;
                Location point = position.clone()
                        .add(Math.cos(strandAngle) * radius, spiralHeight, Math.sin(strandAngle) * radius);
                for (Particle particle : this.style.spiral()) {
                    this.world.spawnParticle(particle, point, 1, 0, 0, 0, 0);
                }
            }

            // Particles flying into the chicken, more and more towards the end
            Particle inflow = this.style.inflow();
            if (inflow != null && this.step % 4 == 0) {
                int count = 4 + (int) (12 * progress);
                this.world.spawnParticle(inflow, position.clone().add(0, 0.6, 0), count, 0.6, 0.6, 0.6, 0.8);
            }
        }
    }

    /** End of the animation: land, grow up with a burst and grant the reward. */
    void summoned(Chicken chicken, Location center, Block clickedBlock, float yaw, SummonStyle style) {
        Location landing = center.clone();
        landing.setYaw(yaw);
        // The block is free again once the chicken has landed (or the teleport failed)
        Spot spot = Spot.of(clickedBlock);
        chicken.teleportAsync(landing)
                .whenComplete((success, error) -> this.summoning.remove(spot))
                .thenAccept(success -> {
                    if (!chicken.isValid()) return;
                    chicken.setAdult();
                    chicken.setAgeLock(false);
                    chicken.setAI(true);
                    chicken.setSilent(false);
                    chicken.setInvulnerable(false);
                    chicken.setGravity(true);
                    chicken.setPersistent(true);

                    World world = chicken.getWorld();
                    Location burst = chicken.getLocation().add(0, 0.5, 0);
                    List<Particle> particles = style.burst();
                    for (int index = 0; index < particles.size(); index++) {
                        int count = BURST_COUNTS[Math.min(index, BURST_COUNTS.length - 1)];
                        world.spawnParticle(particles.get(index), burst, count, 0.3, 0.4, 0.3, 0.15);
                    }
                    world.playSound(burst, style.finish(), 1f, 1f);
                    world.playSound(burst, Sound.ENTITY_CHICKEN_AMBIENT, 1f, 1f);

                    // Block changes / spawns run on the region owning the target
                    Location target = clickedBlock.getLocation().add(0, 1, 0);
                    this.scheduler.runAt(target, () -> this.reward.grant(target));
                });
    }
}
