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
package de.datenente.cyberente.recipes;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.Message;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/** {@code /recipes}: the player's discoveries in a random recipe world; OPs switch random recipes on and off. */
public final class RecipesCommand extends Command implements TreeCommand {

    static final String ADMIN_PERMISSION = "cyberente.recipes.admin";

    static final String RESHUFFLE = "reshuffle";
    static final String DISABLE = "disable";

    static final int ENTRIES_PER_PAGE = 10;

    /** Highest page number the client accepts; a page beyond the last shows the last. */
    static final int MAX_PAGE = 1000;

    private final RandomRecipes recipes;
    private final RecipeDiscoveries discoveries;
    private final Messages messages;

    public RecipesCommand(RandomRecipes recipes, RecipeDiscoveries discoveries, Messages messages) {
        super(
                "recipes",
                messages.raw("command.recipes.description"),
                messages.raw("command.recipes.usage"),
                List.of("rezepte"));
        this.setPermission("cyberente.recipes");
        this.recipes = recipes;
        this.discoveries = discoveries;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String action = args.length == 0 ? "1" : args[0].toLowerCase(Locale.ROOT);
        switch (action) {
            case RESHUFFLE -> reshuffle(sender, args);
            case DISABLE -> disable(sender, args);
            default -> list(sender, action);
        }
        return true;
    }

    private void usage(CommandSender sender) {
        this.messages.send(sender, "common.usage", this.getUsage());
    }

    // region Discoveries
    private void list(CommandSender sender, String pageText) {
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
            return;
        }
        OptionalLong wanted = number(pageText);
        if (wanted.isEmpty()) {
            usage(sender);
            return;
        }
        RandomRecipeMapping mapping = this.recipes.mapping(player.getWorld()).orElse(null);
        if (mapping == null) {
            this.messages.send(player, "recipes.normal-world");
            return;
        }
        String world = player.getWorld().getName();
        List<RecipeDiscoveries.Discovery> found = this.discoveries.of(player, world, mapping);
        if (found.isEmpty()) {
            this.messages.send(player, "recipes.none");
            return;
        }
        int pages = pages(found.size());
        int page = (int) Math.clamp(wanted.getAsLong(), 1, pages);
        this.messages.send(player, "recipes.header", found.size(), mapping.size(), page, pages);
        found.stream()
                .skip((long) (page - 1) * ENTRIES_PER_PAGE)
                .limit(ENTRIES_PER_PAGE)
                .forEach(discovery -> {
                    Component original =
                            Component.translatable(discovery.original().translationKey());
                    Component result = Component.translatable(discovery.result().translationKey());
                    this.messages.send(player, "recipes.entry", original, result);
                });
        if (page < pages) this.messages.send(player, "recipes.more", page + 1);
    }

    static int pages(int entries) {
        return Math.max(1, Math.ceilDiv(entries, ENTRIES_PER_PAGE));
    }

    static OptionalLong number(String text) {
        try {
            return OptionalLong.of(Long.parseLong(text));
        } catch (NumberFormatException ex) {
            return OptionalLong.empty();
        }
    }
    // endregion

    // region Admin
    private void reshuffle(CommandSender sender, String[] args) {
        if (denyAdmin(sender)) return;
        if (args.length < 2 || args.length > 3) {
            usage(sender);
            return;
        }
        String world = args[1].toLowerCase(Locale.ROOT);
        OptionalLong seed = args.length == 3
                ? number(args[2])
                : OptionalLong.of(ThreadLocalRandom.current().nextLong());
        if (seed.isEmpty()) {
            usage(sender);
            return;
        }
        if (!this.recipes.shuffle(world, seed.getAsLong())) {
            this.messages.send(sender, "recipes.unknown-world", world);
            return;
        }
        this.messages.send(sender, "recipes.shuffled", world);
        if (!this.recipes.isIsolated(world)) this.messages.send(sender, "recipes.not-isolated", world);
    }

    private void disable(CommandSender sender, String[] args) {
        if (denyAdmin(sender)) return;
        if (args.length != 2) {
            usage(sender);
            return;
        }
        String world = args[1].toLowerCase(Locale.ROOT);
        String key = this.recipes.disable(world) ? "recipes.disabled" : "recipes.unknown-world";
        this.messages.send(sender, key, world);
    }

    private boolean denyAdmin(CommandSender sender) {
        if (sender.hasPermission(ADMIN_PERMISSION)) return false;
        this.messages.send(sender, "common.no-permission");
        return true;
    }
    // endregion

    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args) {
        if (args.length != 2 || !sender.hasPermission(ADMIN_PERMISSION)) return List.of();
        return Message.filter(this.recipes.worlds(), args[1]);
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.integer("seite", 1, MAX_PAGE));
        root.then(nodes.literal(RESHUFFLE, ADMIN_PERMISSION).then(nodes.rest("argumente")));
        root.then(nodes.literal(DISABLE, ADMIN_PERMISSION).then(nodes.rest("welt")));
    }
}
