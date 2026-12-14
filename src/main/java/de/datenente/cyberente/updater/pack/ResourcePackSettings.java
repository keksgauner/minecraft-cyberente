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

/**
 * {@code resourcePack} from {@code updater.json} (ADR-026, ADR-027): one block for the Java pack and one for the
 * Bedrock files, each with its own switches.
 *
 * @param enabled check and install the pack at all
 * @param repository GitHub {@code owner/name} with the pack releases
 */
public record ResourcePackSettings(boolean enabled, String repository, Java java, Bedrock bedrock) {

    /**
     * {@code resourcePack.java}.
     *
     * @param enabled install the Java pack and send it to Java players on join
     * @param autoUpdate install a new Java pack after a check without a command
     * @param required Java players have to accept the pack
     */
    public record Java(boolean enabled, boolean autoUpdate, boolean required) {}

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
        return new ResourcePackSettings(false, this.repository, this.java, this.bedrock);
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
