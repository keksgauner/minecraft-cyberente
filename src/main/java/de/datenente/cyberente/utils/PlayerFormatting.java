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
package de.datenente.cyberente.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.minimessage.tag.standard.StandardTags;

/**
 * MiniMessage parsers for text written by players (chat, signs), see ADR-011.
 *
 * <p>One place for the rules, so chat and signs allow the same tags.
 */
public final class PlayerFormatting {

    /**
     * Styling tags only. No click/hover/insertion/selector/nbt tags, so player text cannot run
     * commands for other players.
     */
    public static final MiniMessage STYLE_MINI_MESSAGE = MiniMessage.builder()
            .tags(TagResolver.resolver(
                    StandardTags.color(),
                    StandardTags.decorations(),
                    StandardTags.gradient(),
                    StandardTags.rainbow(),
                    StandardTags.transition(),
                    StandardTags.pride(),
                    StandardTags.shadowColor(),
                    StandardTags.reset()))
            .build();

    /** The full standard tag set, for OPs in the chat ({@code cyberente.chat.advanced}). */
    public static final MiniMessage ADVANCED_MINI_MESSAGE =
            MiniMessage.builder().tags(StandardTags.defaults()).build();

    private PlayerFormatting() {}

    /** Parses player text with the style tags only. Unknown or invalid tags stay as text. */
    public static Component parseStyle(String input) {
        return STYLE_MINI_MESSAGE.deserialize(input);
    }

    /**
     * Makes plain text safe for {@link LegacyCodes#toMiniMessage} + {@link #parseStyle}: it comes
     * out exactly as it went in ({@code &} → {@code &&}, tags escaped).
     */
    public static String escape(String plain) {
        return STYLE_MINI_MESSAGE.escapeTags(plain.replace("&", "&&"));
    }

    /** Quick check whether the text may contain MiniMessage tags or {@code &} codes. */
    public static boolean hasFormatting(String input) {
        return input.indexOf('<') >= 0 || input.indexOf('&') >= 0;
    }
}
