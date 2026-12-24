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
import de.datenente.cyberente.messages.Messages;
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
import org.bukkit.Bukkit;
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

    /** How far away the sign may be (config.json sign.range). */
    final int range;

    static final int LINES = 4;
    /** Raw input per line, generous for tags (the sign only shows about 15 characters). */
    public static final int MAX_LINE_LENGTH = 120;

    static final List<String> SUBCOMMANDS = List.of("1", "2", "3", "4", "gradient", "clear", "copy", "paste");
    static final List<String> COLOR_SUGGESTIONS = Stream.concat(
                    NamedTextColor.NAMES.keys().stream().sorted(), Stream.of("#ff8800"))
            .toList();

    final SignColorListener signColorListener;

    /** Copied raw lines per player, until they quit. */
    final Map<UUID, List<String>> clipboard = new ConcurrentHashMap<>();

    final Messages messages;

    public SignCommand(SignColorListener signColorListener, Messages messages, int range) {
        super("sign", messages.raw("command.sign.description"), messages.raw("command.sign.usage"), List.of("schild"));
        this.setPermission(SignColorListener.PERMISSION);
        this.signColorListener = signColorListener;
        this.messages = messages;
        this.range = range;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "common.player-only");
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

        String subcommand = args[0].toLowerCase(Locale.ROOT);
        switch (subcommand) {
            case "1", "2", "3", "4" -> {
                String text = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                setLine(player, sign, side, lines, subcommand, text);
            }
            case "gradient" -> setGradient(player, sign, side, args);
            case "clear" -> {
                List<String> plain = plainLines(sign, side).stream()
                        .map(PlayerFormatting::escape)
                        .toList();
                apply(player, sign, side, plain, "sign.cleared");
            }
            case "copy" -> {
                this.clipboard.put(player.getUniqueId(), List.copyOf(lines));
                this.messages.send(player, "sign.copied");
            }
            case "paste" -> paste(player, sign, side);
            default -> usage(player);
        }
        return true;
    }

    void setLine(Player player, Sign sign, Side side, List<String> lines, String number, String text) {
        if (text.length() > MAX_LINE_LENGTH) {
            this.messages.send(player, "sign.line-too-long", MAX_LINE_LENGTH);
            return;
        }
        lines.set(Integer.parseInt(number) - 1, text);
        apply(player, sign, side, lines, "sign.line-set", number);
    }

    /** {@code /sign gradient <from> <to>}. */
    void setGradient(Player player, Sign sign, Side side, String[] args) {
        String fromColor = args.length == 3 ? args[1] : null;
        String toColor = args.length == 3 ? args[2] : null;
        TextColor from = fromColor == null ? null : color(fromColor);
        TextColor to = toColor == null ? null : color(toColor);
        if (from == null || to == null) {
            this.messages.send(player, "sign.gradient-usage");
            return;
        }
        apply(player, sign, side, gradient(plainLines(sign, side), from, to), "sign.gradient-set");
    }

    void paste(Player player, Sign sign, Side side) {
        List<String> copied = this.clipboard.get(player.getUniqueId());
        if (copied == null) {
            this.messages.send(player, "sign.nothing-copied");
            return;
        }
        apply(player, sign, side, new ArrayList<>(copied), "sign.pasted");
    }

    // region Quick menu
    /** The raw lines (with codes) of the looked-at sign for editing, or null (with a message). */
    public @Nullable List<String> editableLines(Player player) {
        Sign sign = targetSign(player);
        if (sign == null) return null;
        return this.signColorListener.editableLines(sign, sign.getInteractableSideFor(player));
    }

    /** Sets all lines of the looked-at sign at once, with the same checks as {@code /sign <1-4>}. */
    public void setLines(Player player, List<String> rawLines) {
        writeLines(player, rawLines, "sign.lines-set");
    }

    /**
     * Sets all lines like {@link #setLines} but without the success message, before a follow-up
     * action on the same sign (gradient, clear, copy from the menu).
     *
     * @return false if nothing was set (the player got a message why)
     */
    public boolean prepareLines(Player player, List<String> rawLines) {
        return writeLines(player, rawLines, null);
    }

    boolean writeLines(Player player, List<String> rawLines, @Nullable String successKey) {
        Sign sign = targetSign(player);
        if (sign == null) return false;
        for (String line : rawLines) {
            if (line.length() > MAX_LINE_LENGTH) {
                this.messages.send(player, "sign.line-too-long", MAX_LINE_LENGTH);
                return false;
            }
        }
        return apply(player, sign, sign.getInteractableSideFor(player), new ArrayList<>(rawLines), successKey);
    }
    // endregion

    // region Sign helpers
    void usage(Player player) {
        this.messages.send(player, "sign.usage");
    }

    /** The sign the player looks at, or null (with a message). Waxed signs cannot be changed. */
    @Nullable Sign targetSign(Player player) {
        Sign sign = lookedAtSign(player);
        if (sign == null) {
            this.messages.send(player, "sign.look-at", this.range);
            return null;
        }
        if (sign.isWaxed()) {
            this.messages.send(player, "sign.waxed");
            return null;
        }
        return sign;
    }

    /** The sign the player looks at within {@link #range}, without a message. */
    @Nullable Sign lookedAtSign(Player player) {
        Block block = player.getTargetBlockExact(this.range);
        return block != null && block.getState() instanceof Sign sign ? sign : null;
    }

    /**
     * Fires a {@link SignChangeEvent} with the raw lines (formatted by {@link SignColorListener})
     * and writes the result into the sign.
     */
    /**
     * @param successKey message on success, null for none
     * @return whether the sign was changed
     */
    boolean apply(
            Player player, Sign sign, Side side, List<String> rawLines, @Nullable String successKey, Object... args) {
        List<Component> lines = new ArrayList<>(LINES);
        for (int i = 0; i < LINES; i++) lines.add(Component.text(i < rawLines.size() ? rawLines.get(i) : ""));

        Block block = sign.getBlock();
        SignChangeEvent event = new SignChangeEvent(block, player, lines, side);
        if (!event.callEvent()) {
            this.messages.send(player, "sign.not-allowed");
            return false;
        }
        // Fresh state: the listener stored the raw input in the sign in the meantime
        if (!(block.getState() instanceof Sign current)) return false;
        SignSide signSide = current.getSide(side);
        for (int i = 0; i < LINES; i++) {
            Component line = event.line(i);
            signSide.line(i, line == null ? Component.empty() : line);
        }
        current.update();
        if (successKey != null) this.messages.send(player, successKey, args);
        return true;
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
        if (!this.testPermissionSilent(sender) || args.length == 0) return List.of();
        String typed = args[args.length - 1];
        if (args.length == 1) return Message.filter(SUBCOMMANDS, typed);
        String subcommand = args[0];
        if (subcommand.equalsIgnoreCase("gradient") && args.length <= 3) {
            return Message.filter(COLOR_SUGGESTIONS, typed);
        }
        return List.of();
    }

    /** {@code /sign <1-4> }: suggests the current raw text of the line (with codes), to edit it. */
    List<String> currentLine(CommandSender sender, String[] words) {
        if (!(sender instanceof Player player) || words.length == 0) return List.of();
        String lineNumber = words[0];
        int line;
        try {
            line = Integer.parseInt(lineNumber);
        } catch (NumberFormatException ex) {
            return List.of();
        }
        if (line < 1 || line > LINES) return List.of();
        // Folia: suggestions may come from another thread, the sign is only read on the player's region
        if (!Bukkit.isOwnedByCurrentRegion(player)) return List.of();
        Sign sign = lookedAtSign(player);
        if (sign == null) return List.of();
        Side side = sign.getInteractableSideFor(player);
        String text = this.signColorListener.editableLines(sign, side).get(line - 1);
        return text.isEmpty() ? List.of() : List.of(text);
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        nodes.choices(root, List.of("1", "2", "3", "4"), nodes.text("text", this::currentLine));
        root.then(nodes.literal("gradient").then(nodes.rest("farben")));
        nodes.choices(root, List.of("clear", "copy", "paste"), null);
    }
    // endregion
}
