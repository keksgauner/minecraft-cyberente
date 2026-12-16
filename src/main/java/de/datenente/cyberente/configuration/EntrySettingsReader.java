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
package de.datenente.cyberente.configuration;

import de.datenente.cyberente.configuration.mappings.UpdaterObject;
import de.datenente.cyberente.updater.EntrySettings;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Turns an entry of {@code updater.json} into {@link EntrySettings} for {@code /cyberente update info}. */
final class EntrySettingsReader {

    /** Prefixes of the switches of the Java and the Bedrock pack, e.g. {@code java.autoUpdate}. */
    static final String JAVA = "java" + UpdaterConfig.PATH_SEPARATOR;

    static final String BEDROCK = "bedrock" + UpdaterConfig.PATH_SEPARATOR;

    private EntrySettingsReader() {}

    /** The switches of a plugin entry; missing switches show their default. */
    static EntrySettings entry(UpdaterObject.PluginOptions options, EntrySettings.Group group) {
        List<EntrySettings.Switch> switches = new ArrayList<>();
        switches.add(EntrySettings.Switch.of(
                "notify", !Boolean.FALSE.equals(options.getNotify()), EntrySettings.Toggle.NOTIFY));
        switches.add(EntrySettings.Switch.of(
                "autoUpdate", !Boolean.FALSE.equals(options.getAutoUpdate()), EntrySettings.Toggle.AUTO_UPDATE));
        if (group == EntrySettings.Group.PLUGINS) {
            switches.add(EntrySettings.Switch.of(
                    "installMissing",
                    Boolean.TRUE.equals(options.getInstallMissing()),
                    EntrySettings.Toggle.INSTALL_MISSING));
        }
        switches.add(EntrySettings.Switch.list(
                "preReleases",
                Optional.ofNullable(options.getPreReleases()).orElse(List.of()),
                EntrySettings.Toggle.PRE_RELEASES));
        switches.add(EntrySettings.Switch.of(
                "majorUpdates", !Boolean.FALSE.equals(options.getMajorUpdates()), EntrySettings.Toggle.MAJOR_UPDATES));
        switches.add(EntrySettings.Switch.of(
                "requireChecksum", !Boolean.FALSE.equals(options.getRequireChecksum()), EntrySettings.Toggle.NONE));
        if (options.getUseSecret() != null) {
            switches.add(EntrySettings.Switch.of("useSecret", options.getUseSecret(), EntrySettings.Toggle.NONE));
        }
        String plugin = options.getPlugin();
        return new EntrySettings(plugin, plugin.toLowerCase(Locale.ROOT), group, source(options), switches);
    }

    /** Kind and project/repository/link of a plugin entry, e.g. {@code modrinth viaversion}. */
    static String source(UpdaterObject.PluginOptions options) {
        String kind = Optional.ofNullable(options.getSource()).orElse("?");
        String where = switch (kind.toLowerCase(Locale.ROOT)) {
            case "github" -> options.getRepo() + (options.getAsset() == null ? "" : " (" + options.getAsset() + ")");
            case "modrinth", "geysermc" -> options.getProject();
            case "url" -> options.getUrl();
            case "none" -> options.getPage();
            default -> null;
        };
        return where == null ? kind : kind + " " + where;
    }

    /** The switches of the resource pack; Java and Bedrock have their own. */
    static EntrySettings pack(UpdaterObject.ResourcePackOptions pack, String key) {
        UpdaterObject.JavaOptions java = Optional.ofNullable(pack.getJava()).orElseGet(UpdaterObject.JavaOptions::new);
        UpdaterObject.BedrockOptions bedrock =
                Optional.ofNullable(pack.getBedrock()).orElseGet(UpdaterObject.BedrockOptions::new);
        List<EntrySettings.Switch> switches = List.of(
                EntrySettings.Switch.of("notify", pack.isNotify(), EntrySettings.Toggle.NOTIFY),
                EntrySettings.Switch.of(JAVA + "enabled", java.isEnabled(), EntrySettings.Toggle.NONE),
                EntrySettings.Switch.of(JAVA + "autoUpdate", java.isAutoUpdate(), EntrySettings.Toggle.AUTO_UPDATE),
                EntrySettings.Switch.of(JAVA + "required", java.isRequired(), EntrySettings.Toggle.NONE),
                EntrySettings.Switch.of(BEDROCK + "enabled", bedrock.isEnabled(), EntrySettings.Toggle.NONE),
                EntrySettings.Switch.of(
                        BEDROCK + "autoUpdate", bedrock.isAutoUpdate(), EntrySettings.Toggle.AUTO_UPDATE),
                EntrySettings.Switch.list(
                        "preReleases",
                        Optional.ofNullable(pack.getPreReleases()).orElse(List.of()),
                        EntrySettings.Toggle.PRE_RELEASES),
                EntrySettings.Switch.of("majorUpdates", pack.isMajorUpdates(), EntrySettings.Toggle.MAJOR_UPDATES));
        return new EntrySettings(
                ResourcePackTarget.NAME, key, EntrySettings.Group.RESOURCE_PACK, "github " + pack.getRepo(), switches);
    }
}
