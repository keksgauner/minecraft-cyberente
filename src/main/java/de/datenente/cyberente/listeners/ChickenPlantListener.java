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
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.Message;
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
 * Plant a (cooked) chicken on farmland and watch it grow. What happens after it has grown up is
 * decided by the {@link ChickenReward} strategy.
 */
public class ChickenPlantListener implements Listener {

    static final int GROWTH_STEPS = 13;

    final TaskScheduler scheduler;
    final ChickenReward reward;

    public ChickenPlantListener(TaskScheduler scheduler, ChickenReward reward) {
        this.scheduler = scheduler;
        this.reward = reward;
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

        Location location = clickedBlock.getLocation().add(0.5, 1.0, 0.5);
        World world = location.getWorld();
        Player player = interactEvent.getPlayer();

        if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }

        world.spawnParticle(Particle.HAPPY_VILLAGER, location, 10, 0.3, 0.5, 0.3);

        Chicken chicken = world.spawn(location.clone().add(0, -0.3, 0), Chicken.class, c -> {
            c.setBaby();
            c.setAgeLock(true);
            c.setAI(false);
            c.setSilent(true);
            c.setInvulnerable(true);
            c.setGravity(false);
            // Not saved while growing: if the chunk unloads, the growth task is retired and the
            // chicken would otherwise stay a floating, invulnerable baby forever
            c.setPersistent(false);
        });

        // Wachsen simulieren
        // Runs on the chicken's region; the task retires automatically if the chicken is removed
        this.scheduler.runOnTimer(
                chicken,
                new Consumer<TaskHandle>() {
                    int tick = 0;
                    double offset = -0.3;

                    @Override
                    public void accept(TaskHandle handle) {
                        if (tick >= GROWTH_STEPS) {
                            handle.cancel();
                            ChickenPlantListener.this.scheduler.runOnLater(
                                    chicken, () -> growUp(chicken, clickedBlock, world), null, 2L);
                            return;
                        }

                        offset += 0.01;
                        chicken.teleportAsync(location.clone().add(0, offset, 0))
                                .whenComplete((success, ex) -> {
                                    if (ex != null) {
                                        Message.send(player, "<red>An error occurred while trying to teleport!</red>");
                                    }
                                });
                        tick++;
                    }
                },
                null,
                1L,
                20L);
    }

    void growUp(Chicken chicken, Block clickedBlock, World world) {
        Location target = clickedBlock.getLocation().add(0, 1, 0);
        chicken.teleportAsync(target).thenAccept(success -> {
            if (!chicken.isValid()) return;
            chicken.setAdult();
            chicken.setAgeLock(false);
            chicken.setAI(true);
            chicken.setSilent(false);
            chicken.setInvulnerable(false);
            chicken.setGravity(true);
            chicken.setPersistent(true);
            world.playSound(chicken.getLocation(), Sound.ENTITY_CHICKEN_AMBIENT, 1f, 1f);

            // Block changes / spawns run on the region owning the target
            this.scheduler.runAt(target, () -> this.reward.grant(target));
        });
    }
}
