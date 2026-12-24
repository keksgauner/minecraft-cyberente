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

import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.configuration.UpdaterState;
import de.datenente.cyberente.updater.pack.ActivePack;
import de.datenente.cyberente.updater.pack.ResourcePackTarget;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.bukkit.plugin.Plugin;

/** Collects what {@code /cyberente update info} shows about one entry. Async only (reads the backup folder). */
final class EntryInfoReader {

    final Plugin plugin;
    final Path selfJar;
    final UpdaterConfig config;
    final UpdaterState state;

    EntryInfoReader(Plugin plugin, Path selfJar, UpdaterConfig config, UpdaterState state) {
        this.plugin = plugin;
        this.selfJar = selfJar;
        this.config = config;
        this.state = state;
    }

    /** Switches, source, versions of the last check of {@code current} (no new request) and backups. */
    EntryInfo info(EntrySettings settings, Updater current) {
        Optional<UpdateStatus> status = current.status(settings.key());
        Optional<UpdateTarget> target = current.target(settings.key());
        Optional<Plugin> loaded = loaded(settings);
        String installed =
                status.map(found -> found.installed().text()).orElseGet(() -> installedVersion(settings, loaded));
        String available = status.map(UpdateStatus::available).orElse(UpdateStatus.NONE);
        MessageLine state = status.map(found -> MessageLine.of(found.stateKey()))
                .orElseGet(() -> notChecked(settings, target.isPresent(), loaded.isPresent()));
        List<String> files = target.map(UpdateTarget::backupFiles).orElseGet(() -> backupFiles(settings, loaded));
        Backups backups = new Backups(
                this.plugin.getLogger(), this.plugin.getDataFolder().toPath().resolve(UpdaterFactory.BACKUP_FOLDER));
        return new EntryInfo(
                settings,
                installed,
                available,
                state,
                backups.summary(files),
                this.config.getBackupRetention(),
                this.state.lastCheck().orElse(null));
    }

    /** The plugin of an entry, if it is loaded; none for the resource pack. */
    Optional<Plugin> loaded(EntrySettings settings) {
        if (settings.group() == EntrySettings.Group.RESOURCE_PACK) return Optional.empty();
        if (settings.name().equalsIgnoreCase(this.plugin.getName())) return Optional.of(this.plugin);
        return Optional.ofNullable(this.plugin.getServer().getPluginManager().getPlugin(settings.name()));
    }

    /** Without a check: the version of the loaded plugin, the active Java pack or {@code -}. */
    String installedVersion(EntrySettings settings, Optional<Plugin> loaded) {
        if (settings.group() == EntrySettings.Group.RESOURCE_PACK) {
            return this.state.activePack().map(ActivePack::version).orElse(Installed.NOTHING);
        }
        return loaded.map(found -> found.getPluginMeta().getVersion()).orElse(Installed.NOTHING);
    }

    /** Why an entry has no status: updater off, ignored, not checked yet, not installed or skipped (log). */
    MessageLine notChecked(EntrySettings settings, boolean hasTarget, boolean installed) {
        if (!this.config.isEnabled()) return MessageLine.of("updater.info.state-off");
        if (settings.ignored()) return MessageLine.of("updater.info.state-ignored");
        if (hasTarget) return MessageLine.of(UpdateStatus.State.NOT_CHECKED.key);
        if (settings.group() != EntrySettings.Group.RESOURCE_PACK && !installed) {
            return MessageLine.of("updater.info.state-not-installed");
        }
        return MessageLine.of("updater.info.state-skipped");
    }

    /** The backed up files of an entry without a target: the jar of the loaded plugin or the Bedrock files. */
    List<String> backupFiles(EntrySettings settings, Optional<Plugin> loaded) {
        if (settings.group() == EntrySettings.Group.RESOURCE_PACK) return ResourcePackTarget.BACKUP_FILES;
        Optional<Path> jar = loaded.flatMap(
                found -> found == this.plugin ? Optional.of(this.selfJar) : UpdateTargets.jarPath(found));
        return jar.map(path -> List.of(path.getFileName().toString())).orElse(List.of());
    }
}
