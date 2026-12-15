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

import de.datenente.cyberente.updater.PreReleases;
import java.nio.file.Path;
import java.util.List;

/**
 * {@code resourcePack} from {@code updater.json} (ADR-026, ADR-027): one block for the Java pack and one for the
 * Bedrock files, each with its own switches.
 *
 * @param enabled check and install the pack at all ({@code resourcePack.notify})
 * @param repository GitHub {@code owner/name} with the pack releases
 * @param preReleases the kinds of pack pre-releases offered as well (default none)
 * @param majorUpdates a pack with a newer major version than CyberEnte is installable too (default true)
 */
public record ResourcePackSettings(
        boolean enabled, String repository, PreReleases preReleases, boolean majorUpdates, Java java, Bedrock bedrock) {

    /** Only stable pack releases of CyberEnte's major version. */
    public ResourcePackSettings(boolean enabled, String repository, Java java, Bedrock bedrock) {
        this(enabled, repository, PreReleases.NONE, false, java, bedrock);
    }

    /**
     * {@code resourcePack.java}.
     *
     * @param enabled install the Java pack and send it to Java players on join
     * @param autoUpdate install a new Java pack after a check without a command
     * @param required Java players have to accept the pack
     * @param prompt the question on the client, MiniMessage lines
     */
    public record Java(boolean enabled, boolean autoUpdate, boolean required, List<String> prompt) {

        public Java {
            prompt = prompt.isEmpty() ? DEFAULT_PROMPT : List.copyOf(prompt);
        }

        /** With the default prompt. */
        public Java(boolean enabled, boolean autoUpdate, boolean required) {
            this(enabled, autoUpdate, required, DEFAULT_PROMPT);
        }
    }

    /** The question shown on the client before it downloads the pack. */
    public static final List<String> DEFAULT_PROMPT = List.of(
            "<gold><bold>CyberEnte</bold></gold> <gray>\u2013 Resource Pack</gray>",
            "<white>Texturen für Autos, Flaggen, Brot und Cola.</white>",
            "<gray>Bitte annehmen, sonst sehen einige Dinge falsch aus.</gray>");

    /**
     * {@code resourcePack.bedrock}.
     *
     * @param enabled install the Bedrock pack and the mappings into Geyser's folders
     * @param autoUpdate install new Bedrock files after a check without a command
     * @param geyserFolder Geyser's plugin folder
     */
    public record Bedrock(boolean enabled, boolean autoUpdate, Path geyserFolder) {}

    /** The same settings with the pack switched off (updater disabled). */
    public ResourcePackSettings disabled() {
        return new ResourcePackSettings(
                false, this.repository, this.preReleases, this.majorUpdates, this.java, this.bedrock);
    }

    /** The plugin installs the Java pack and sends it on join. */
    public boolean sendsJava() {
        return this.enabled && this.java.enabled();
    }

    /** The plugin installs the Bedrock files (if Geyser's folder exists). */
    public boolean usesBedrock() {
        return this.enabled && this.bedrock.enabled();
    }

    /** Java part that is installed after a check without a command. */
    public boolean autoUpdatesJava() {
        return sendsJava() && this.java.autoUpdate();
    }

    /** Bedrock part that is installed after a check without a command. */
    public boolean autoUpdatesBedrock() {
        return usesBedrock() && this.bedrock.autoUpdate();
    }
}
