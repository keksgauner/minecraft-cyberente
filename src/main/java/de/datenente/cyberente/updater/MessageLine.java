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
package de.datenente.cyberente.updater;

import java.util.List;

/**
 * A message of the updater: key in messages.json and its values. A value that is itself a {@code MessageLine}
 * is rendered as a component (e.g. the state in a row of the overview), a {@link Joined} as lines below each other
 * (hover texts) and a {@link CommandLink} as a clickable command ({@link UpdateOutput}).
 */
public record MessageLine(String key, List<Object> values) {

    public MessageLine {
        values = List.copyOf(values);
    }

    public static MessageLine of(String key, Object... values) {
        return new MessageLine(key, List.of(values));
    }

    /** Several lines as one value, one below the other (e.g. the details in a hover text). */
    public record Joined(List<MessageLine> lines) {

        public Joined {
            lines = List.copyOf(lines);
        }

        public static Joined of(MessageLine... lines) {
            return new Joined(List.of(lines));
        }
    }
}
