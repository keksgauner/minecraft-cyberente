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
package de.datenente.cyberente.updater.pack;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * {@code resourcePack} in {@code updater.json}.
 *
 * @param enabled the pack is checked and installable at all
 * @param repository GitHub {@code owner/name} with the pack releases
 * @param java how Java players get the pack
 * @param required Java players have to accept the pack (the client disconnects otherwise)
 * @param geyserFolder Geyser's plugin folder; Bedrock files go into its {@code packs} and {@code custom_mappings}
 */
public record ResourcePackSettings(
        boolean enabled, String repository, JavaDelivery java, boolean required, Path geyserFolder) {

    /** Values of {@code java}. */
    public enum JavaDelivery {
        /** The plugin sends the pack on join. */
        JOIN,
        /** Not sent (e.g. when it comes from {@code server.properties}). */
        OFF;

        /** Empty for unknown values. */
        public static Optional<JavaDelivery> parse(@Nullable String text) {
            if (text == null) return Optional.empty();
            for (JavaDelivery delivery : values()) {
                if (delivery.name().equals(text.trim().toUpperCase(Locale.ROOT))) return Optional.of(delivery);
            }
            return Optional.empty();
        }
    }

    public boolean sendsJava() {
        return this.enabled && this.java == JavaDelivery.JOIN;
    }
}
