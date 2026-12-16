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
import org.jspecify.annotations.Nullable;

/**
 * One entry of {@code updater.json} as it is in the file, for {@code /cyberente update info <entry>}: its switches
 * and its source. Read from the file, so it is there even when the updater is off or the entry is ignored.
 *
 * @param name the plugin name ({@code ResourcePack} for the resource pack)
 * @param key the key in commands (lower case, {@code resourcepack})
 * @param group the section of the file
 * @param source kind and project/repository/link, e.g. {@code modrinth viaversion}
 * @param switches every switch of the entry, in the order of the file
 */
public record EntrySettings(String name, String key, Group group, String source, List<Switch> switches) {

    public EntrySettings {
        switches = List.copyOf(switches);
    }

    /** The section of {@code updater.json} an entry is in. */
    public enum Group {
        CYBERENTE("cyberente"),
        PLUGINS("plugins"),
        RESOURCE_PACK("resourcePack");

        final String section;

        Group(String section) {
            this.section = section;
        }

        /** The name of the section in the file. */
        public String section() {
            return this.section;
        }
    }

    /** The subcommand that changes a switch; {@link #NONE} = only in the file. */
    public enum Toggle {
        NOTIFY("notify"),
        AUTO_UPDATE("autoupdate"),
        INSTALL_MISSING("installmissing"),
        PRE_RELEASES("prereleases"),
        MAJOR_UPDATES("majorupdates"),
        NONE("");

        final String word;

        Toggle(String word) {
            this.word = word;
        }

        /** The word after {@code /cyberente update}, e.g. {@code autoupdate}. */
        public String word() {
            return this.word;
        }
    }

    /**
     * One switch.
     *
     * @param name the key in the file, e.g. {@code autoUpdate} or {@code java.autoUpdate}
     * @param on the value of an on/off switch; {@code null} for a list ({@code preReleases})
     * @param kinds the value of a list switch (empty = none)
     * @param toggle the subcommand that changes it
     */
    public record Switch(String name, @Nullable Boolean on, List<String> kinds, Toggle toggle) {

        public Switch {
            kinds = List.copyOf(kinds);
        }

        public static Switch of(String name, boolean on, Toggle toggle) {
            return new Switch(name, on, List.of(), toggle);
        }

        public static Switch list(String name, List<String> kinds, Toggle toggle) {
            return new Switch(name, null, kinds, toggle);
        }
    }

    /** {@code notify: false}: the entry is not checked, not reported and not installed. */
    public boolean ignored() {
        return this.switches.stream()
                .anyMatch(entry -> entry.toggle() == Toggle.NOTIFY && Boolean.FALSE.equals(entry.on()));
    }
}
