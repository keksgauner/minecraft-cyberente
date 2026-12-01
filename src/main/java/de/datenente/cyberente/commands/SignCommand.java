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
package de.datenente.cyberente.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.listeners.SignColorListener;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.PlayerFormatting;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.sign.Side;
import org.bukkit.block.sign.SignSide;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

/**
 * {@code /sign}: formatting that does not fit while typing on the sign (phase 2 of the colored
 * signs). Works on the sign the player looks at, on the side facing them.
 *
 * <ul>
 *   <li>{@code /sign <1-4> <text>} – sets one line ({@code &} codes and style tags)
 *   <li>{@code /sign gradient <farbe1> <farbe2>} – one gradient over all lines
 *   <li>{@code /sign clear} – removes all formatting, keeps the text
 *   <li>{@code /sign copy} / {@code /sign paste} – copies text and formatting to another sign
 * </ul>
 *
 * Every change fires its own {@link SignChangeEvent} first: protection plugins can cancel it, and
 * {@link SignColorListener} formats the lines and stores the raw input like for typed text.
 */
public class SignCommand extends Command implements Listener, TreeCommand {

    static final int RANGE = 5;
    static final int LINES = 4;
    /** Raw input per line, generous for tags (the sign only shows about 15 characters). */
    static final int MAX_LINE_LENGTH = 120;

    static final List<String> SUBCOMMANDS = List.of("1", "2", "3", "4", "gradient", "clear", "copy", "paste");
    static final List<String> COLOR_SUGGESTIONS = Stream.concat(
                    NamedTextColor.NAMES.keys().stream().sorted(), Stream.of("#ff8800"))
            .toList();

    final SignColorListener signColorListener;

    /** Copied raw lines per player, until they quit. */
    final Map<UUID, List<String>> clipboard = new ConcurrentHashMap<>();

    public SignCommand(SignColorListener signColorListener) {
        super(
                "sign",
                "Schilder farbig gestalten",
                "/sign <1-4> <text> | gradient <farbe1> <farbe2> | clear | copy | paste",
                List.of("schild"));
        this.setPermission(SignColorListener.PERMISSION);
        this.signColorListener = signColorListener;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            Message.send(sender, "<red>Dieser Befehl kann nur von einem Spieler ausgeführt werden.</red>");
            return true;
        }
        if (args.length == 0) {
            usage(player);
            return true;
        }

        // Folia: commands run on the player's region, the sign is in reach and therefore in it too
        Sign sign = targetSign(player);
        if (sign == null) return true;
        Side side = sign.getInteractableSideFor(player);
        List<String> lines = this.signColorListener.editableLines(sign, side);

        String type = args[0].toLowerCase(Locale.ROOT);
        switch (type) {
            case "1", "2", "3", "4" -> {
                String text = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                if (text.length() > MAX_LINE_LENGTH) {
                    Message.send(player, "<red>Die Zeile ist zu lang (max. {0} Zeichen).</red>", MAX_LINE_LENGTH);
                    return true;
                }
                lines.set(Integer.parseInt(type) - 1, text);
                apply(player, sign, side, lines, "<green>Zeile {0} gesetzt.</green>", type);
            }
            case "gradient" -> {
                TextColor from = args.length == 3 ? color(args[1]) : null;
                TextColor to = args.length == 3 ? color(args[2]) : null;
                if (from == null || to == null) {
                    Message.send(
                            player,
                            "<red>Benutze /sign gradient <farbe1> <farbe2></red> <gray>(Farbname oder #rrggbb)</gray>");
                    return true;
                }
                apply(
                        player,
                        sign,
                        side,
                        gradient(plainLines(sign, side), from, to),
                        "<green>Verlauf gesetzt.</green>");
            }
            case "clear" -> {
                List<String> plain = plainLines(sign, side).stream()
                        .map(PlayerFormatting::escape)
                        .toList();
                apply(player, sign, side, plain, "<green>Formatierung entfernt.</green>");
            }
            case "copy" -> {
                this.clipboard.put(player.getUniqueId(), List.copyOf(lines));
                Message.send(player, "<green>Schild kopiert.</green> <gray>Einfügen mit /sign paste</gray>");
            }
            case "paste" -> {
                List<String> copied = this.clipboard.get(player.getUniqueId());
                if (copied == null) {
                    Message.send(player, "<red>Du hast noch kein Schild kopiert (/sign copy).</red>");
                    return true;
                }
                apply(player, sign, side, new ArrayList<>(copied), "<green>Schild eingefügt.</green>");
            }
            default -> usage(player);
        }
        return true;
    }

    // region Sign helpers
    static void usage(Player player) {
        Message.send(player, "<gold>Nutzung:</gold> <gray>(schau dabei auf ein Schild)</gray>");
        Message.send(player, "<gray>/sign <1-4> <text> \u00B7 /sign gradient <farbe1> <farbe2></gray>");
        Message.send(player, "<gray>/sign clear \u00B7 /sign copy \u00B7 /sign paste</gray>");
    }

    /** The sign the player looks at, or null (with a message). Waxed signs cannot be changed. */
    static @Nullable Sign targetSign(Player player) {
        Block block = player.getTargetBlockExact(RANGE);
        if (block == null || !(block.getState() instanceof Sign sign)) {
            Message.send(player, "<red>Schau auf ein Schild (max. {0} Blöcke entfernt).</red>", RANGE);
            return null;
        }
        if (sign.isWaxed()) {
            Message.send(player, "<red>Dieses Schild ist gewachst und kann nicht geändert werden.</red>");
            return null;
        }
        return sign;
    }

    /**
     * Fires a {@link SignChangeEvent} with the raw lines (formatted by {@link SignColorListener})
     * and writes the result into the sign.
     */
    void apply(Player player, Sign sign, Side side, List<String> rawLines, String success, Object... args) {
        List<Component> lines = new ArrayList<>(LINES);
        for (int i = 0; i < LINES; i++) lines.add(Component.text(i < rawLines.size() ? rawLines.get(i) : ""));

        Block block = sign.getBlock();
        SignChangeEvent event = new SignChangeEvent(block, player, lines, side);
        if (!event.callEvent()) {
            Message.send(player, "<red>Du darfst dieses Schild nicht ändern.</red>");
            return;
        }
        // Fresh state: the listener stored the raw input in the sign in the meantime
        if (!(block.getState() instanceof Sign current)) return;
        SignSide signSide = current.getSide(side);
        for (int i = 0; i < LINES; i++) {
            Component line = event.line(i);
            signSide.line(i, line == null ? Component.empty() : line);
        }
        current.update();
        Message.send(player, success, args);
    }

    static List<String> plainLines(Sign sign, Side side) {
        return sign.getSide(side).lines().stream()
                .map(line -> PlainTextComponentSerializer.plainText().serialize(line))
                .toList();
    }

    /**
     * One gradient over all lines: the characters are counted over all lines, every line gets the
     * part of the gradient its characters lie in (a gradient tag per line, so it stays editable).
     */
    static List<String> gradient(List<String> plain, TextColor from, TextColor to) {
        int total = plain.stream().mapToInt(String::length).sum();
        List<String> result = new ArrayList<>(plain.size());
        int position = 0;
        for (String line : plain) {
            if (line.isEmpty()) {
                result.add("");
                continue;
            }
            float start = total <= 1 ? 0f : (float) position / (total - 1);
            float end = total <= 1 ? 1f : (float) (position + line.length() - 1) / (total - 1);
            String startColor = TextColor.lerp(start, from, to).asHexString();
            String endColor = TextColor.lerp(end, from, to).asHexString();
            result.add(
                    "<gradient:" + startColor + ":" + endColor + ">" + PlayerFormatting.escape(line) + "</gradient>");
            position += line.length();
        }
        return result;
    }

    /** A color name ({@code red}, {@code gold} …) or {@code #rrggbb}. */
    static @Nullable TextColor color(String input) {
        String name = input.toLowerCase(Locale.ROOT);
        if (name.startsWith("#")) return TextColor.fromHexString(name);
        return NamedTextColor.NAMES.value(name);
    }
    // endregion

    // region Events
    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        this.clipboard.remove(event.getPlayer().getUniqueId());
    }
    // endregion

    // region Command tree and suggestions
    @Override
    public @NotNull List<String> tabComplete(
            @NotNull CommandSender sender, @NotNull String alias, @NotNull String @NotNull [] args)
            throws IllegalArgumentException {
        if (!this.testPermissionSilent(sender)) return List.of();
        if (args.length == 1) return Message.filter(SUBCOMMANDS, args[0]);
        if (args[0].equalsIgnoreCase("gradient") && (args.length == 2 || args.length == 3)) {
            return Message.filter(COLOR_SUGGESTIONS, args[args.length - 1]);
        }
        return List.of();
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, List.of("1", "2", "3", "4"), nodes.rest("text"));
        root.then(nodes.literal("gradient").then(nodes.rest("farben")));
        nodes.choices(root, List.of("clear", "copy", "paste"), null);
    }
    // endregion
}
