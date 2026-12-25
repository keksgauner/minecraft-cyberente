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
package de.datenente.cyberente.moon.structures;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * Writes NBT the way the game reads structure templates: compressed, with a nameless compound as root. Knows only what
 * a template needs: a {@link Map} is a compound, a {@link List} a list, an {@link Integer} an int and a {@link String}
 * a string.
 */
final class NbtWriter {

    private static final int END = 0;
    private static final int INT = 3;
    private static final int STRING = 8;
    private static final int LIST = 9;
    private static final int COMPOUND = 10;

    private NbtWriter() {}

    static byte[] compressed(Map<String, Object> root) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeByte(COMPOUND);
            out.writeUTF("");
            write(out, root);
        }
        return bytes.toByteArray();
    }

    private static int type(Object value) {
        return switch (value) {
            case Integer ignored -> INT;
            case String ignored -> STRING;
            case List<?> ignored -> LIST;
            case Map<?, ?> ignored -> COMPOUND;
            default -> throw new IllegalArgumentException("No NBT type for " + value.getClass());
        };
    }

    private static void write(DataOutputStream out, Object value) throws IOException {
        switch (value) {
            case Integer number -> out.writeInt(number);
            case String text -> out.writeUTF(text);
            case List<?> list -> {
                out.writeByte(list.isEmpty() ? END : type(list.getFirst()));
                out.writeInt(list.size());
                for (Object element : list) write(out, element);
            }
            case Map<?, ?> compound -> {
                for (Map.Entry<?, ?> entry : compound.entrySet()) {
                    out.writeByte(type(entry.getValue()));
                    out.writeUTF((String) entry.getKey());
                    write(out, entry.getValue());
                }
                out.writeByte(END);
            }
            default -> throw new IllegalArgumentException("No NBT type for " + value.getClass());
        }
    }
}
