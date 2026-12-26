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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.configuration.mappings.UpdaterObject;
import de.datenente.cyberente.restart.AutoRestartSettings;
import de.datenente.cyberente.updater.EntrySettings;
import de.datenente.cyberente.updater.PluginEntry;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdaterConfigTest {

    static final Logger LOGGER = Logger.getLogger(UpdaterConfigTest.class.getName());

    static UpdaterConfig config(Path folder, String json) throws IOException {
        Files.writeString(folder.resolve(UpdaterConfig.FILE_NAME), json, StandardCharsets.UTF_8);
        return new UpdaterConfig(LOGGER, folder);
    }

    static String written(Path folder) throws IOException {
        return Files.readString(folder.resolve(UpdaterConfig.FILE_NAME), StandardCharsets.UTF_8);
    }

    @Test
    void newFileHasTheServerPlugins(@TempDir Path folder) {
        UpdaterConfig config = new UpdaterConfig(LOGGER, folder);
        assertTrue(config.isNotify());
        List<PluginEntry> entries = config.getPluginEntries();
        assertEquals(
                List.of(
                        "Geyser-Spigot",
                        "floodgate",
                        "ViaVersion",
                        "ViaBackwards",
                        "ViaRewind",
                        "InteractionVisualizer",
                        "NBTAPI",
                        "Plan",
                        "BlueMap"),
                entries.stream().map(PluginEntry::plugin).toList());
        // Calculator is an own plugin without a source
        assertTrue(entries.stream().noneMatch(entry -> entry.plugin().equalsIgnoreCase("Calculator")));
        // Geyser and Floodgate over the GeyserMC download API
        assertEquals(PluginEntry.SourceType.GEYSERMC, entries.get(0).source());
        assertEquals("geyser", entries.get(0).project());
        assertEquals(PluginEntry.SourceType.GEYSERMC, entries.get(1).source());
        assertEquals("floodgate", entries.get(1).project());
        assertTrue(entries.subList(2, entries.size()).stream()
                .allMatch(entry -> entry.source() == PluginEntry.SourceType.MODRINTH));
        ResourcePackSettings pack = config.getResourcePackSettings();
        assertTrue(pack.sendsJava());
        assertFalse(pack.java().required());
        assertEquals(ResourcePackSettings.DEFAULT_PROMPT, pack.java().prompt());
        // the prompt is valid MiniMessage
        net.kyori.adventure.text.minimessage.MiniMessage strict =
                net.kyori.adventure.text.minimessage.MiniMessage.builder()
                        .strict(true)
                        .build();
        pack.java().prompt().forEach(strict::deserialize);
        assertEquals(Path.of("plugins", "Geyser-Spigot"), pack.bedrock().geyserFolder());
        assertEquals(Duration.ofHours(8), config.getCheckInterval());
        assertTrue(config.isCheckOnStart());
        // The whole updater is off until switched on
        assertFalse(config.isEnabled());
        assertFalse(config.getSettings().enabled());
        List<PluginEntry> own = config.getOwnEntries();
        assertEquals(
                List.of("CyberEnte", "CyberEnte-Extended", "CyberEnte-Space"),
                own.stream().map(PluginEntry::plugin).toList());
        assertTrue(own.stream().allMatch(entry -> entry.source() == PluginEntry.SourceType.GITHUB));
        // every entry: notify, autoUpdate, majorUpdates and requireChecksum on, no pre-releases; autoRestart off
        // (User, 2026-12-15)
        assertTrue(own.stream().allMatch(PluginEntry::autoUpdate));
        assertTrue(entries.stream()
                .allMatch(entry -> entry.autoUpdate()
                        && entry.preReleases().isEmpty()
                        && entry.majorUpdates()
                        && entry.requireChecksum()));
        assertTrue(pack.autoUpdatesJava());
        assertTrue(pack.autoUpdatesBedrock());
        assertTrue(pack.preReleases().isEmpty());
        assertTrue(pack.majorUpdates());
        assertEquals(AutoRestartSettings.OFF, config.getAutoRestartSettings());
        assertEquals(UpdaterConfig.CONFIG_VERSION, config.getStorage().getConfigVersion());
    }

    @Test
    void preReleasesAndAutoRestartAreRead(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"configVersion": 3, "enabled": true,
                 "plugins": [{"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion",
                              "preReleases": true}],
                 "resourcePack": {"preReleases": true},
                 "autoRestart": {"emptyServer": false, "countdown": true, "countdownSeconds": 120}}
                """);
        // the switch of older files: true = alpha, beta, rc and snapshot
        PreReleases known = PreReleases.of(PreReleases.ALL_KNOWN);
        assertEquals(known, config.getPluginEntries().getFirst().preReleases());
        assertEquals(known, config.getResourcePackSettings().preReleases());
        assertTrue(written(folder).contains("\"alpha\",\n"), written(folder));
        UpdaterConfig list = config(folder, """
                {"configVersion": 6,
                 "plugins": [{"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion",
                              "preReleases": ["beta", "rc"]},
                             {"plugin": "Plan", "source": "modrinth", "project": "plan", "preReleases": ["nightly"]}],
                 "resourcePack": {"preReleases": ["snapshot", "nightly"]}}
                """);
        assertEquals(
                PreReleases.of(PreReleases.Kind.BETA, PreReleases.Kind.RC),
                list.getPluginEntries().getFirst().preReleases());
        // an unknown kind: the entry is skipped, the pack only gets stable releases
        assertEquals(1, list.getPluginEntries().size());
        assertTrue(list.getResourcePackSettings().preReleases().isEmpty());
        assertEquals(new AutoRestartSettings(false, true, 120), config.getAutoRestartSettings());
        UpdaterConfig odd = config(folder, """
                {"configVersion": 3, "autoRestart": {"emptyServer": true, "countdownSeconds": 0}}
                """);
        assertEquals(
                new AutoRestartSettings(true, false, AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS),
                odd.getAutoRestartSettings());
    }

    @Test
    void migrationSplitsTheAutoRestartMode(@TempDir Path folder) throws IOException {
        // version 2: one switch and a mode
        UpdaterConfig countdown = config(folder, """
                {"configVersion": 2, "autoRestart": {"enabled": true, "when": "countdown", "countdownSeconds": 90}}
                """);
        assertEquals(new AutoRestartSettings(true, true, 90), countdown.getAutoRestartSettings());
        String written = written(folder);
        assertTrue(written.contains("\"configVersion\": " + UpdaterConfig.CONFIG_VERSION), written);
        assertFalse(written.contains("\"when\""), written);
        UpdaterConfig empty = config(folder, """
                {"configVersion": 2, "autoRestart": {"enabled": true, "when": "empty"}}
                """);
        assertEquals(new AutoRestartSettings(true, false, 180), empty.getAutoRestartSettings());
        UpdaterConfig off = config(folder, """
                {"configVersion": 2, "autoRestart": {"enabled": false, "when": "countdown"}}
                """);
        assertEquals(AutoRestartSettings.OFF, off.getAutoRestartSettings());
    }

    @Test
    void migrationTurnsEnabledIntoNotify(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"configVersion": 3, "enabled": true,
                 "plugins": [{"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion", "enabled": false,
                              "autoUpdate": true},
                             {"plugin": "Plan", "source": "modrinth", "project": "plan", "enabled": true}],
                 "resourcePack": {"enabled": false}}
                """);
        // nothing lost: ViaVersion stays ignored, Plan stays checked, the pack stays off
        assertEquals(
                List.of("Plan"),
                config.getPluginEntries().stream().map(PluginEntry::plugin).toList());
        assertFalse(config.getResourcePackSettings().enabled());
        assertTrue(config.getPluginEntries().getFirst().majorUpdates());
        String written = written(folder);
        assertTrue(written.contains("\"notify\": false"), written);
        assertTrue(written.contains("\"autoUpdate\": true"), written);
        // only the main switch is still called enabled
        assertTrue(
                UpdaterConfig.allEntries(config.getStorage()).stream().allMatch(entry -> entry.getEnabled() == null));
        assertEquals(null, config.getStorage().getResourcePack().getEnabled());
        assertEquals(UpdaterConfig.Change.CHANGED, config.change("viaversion", UpdaterConfig.Setting.NOTIFY, true));
    }

    @Test
    void migrationShortensTheOldCountdown(@TempDir Path folder) throws IOException {
        UpdaterConfig old = config(folder, """
                {"configVersion": 6, "autoRestart": {"emptyServer": true, "countdownSeconds": 300}}
                """);
        assertEquals(new AutoRestartSettings(true, false, 180, 60), old.getAutoRestartSettings());
        String written = written(folder);
        assertTrue(written.contains("\"emptyDelaySeconds\": 60"), written);
        assertTrue(written.contains("\"countdownSeconds\": 180"), written);
        // another value is the admin's choice and stays
        UpdaterConfig own = config(folder, """
                {"configVersion": 6, "autoRestart": {"countdown": true, "countdownSeconds": 240}}
                """);
        assertEquals(240, own.getAutoRestartSettings().countdownSeconds());
        // a current file keeps 300
        UpdaterConfig current = config(folder, """
                {"configVersion": 7, "autoRestart": {"countdownSeconds": 300, "emptyDelaySeconds": 15}}
                """);
        assertEquals(300, current.getAutoRestartSettings().countdownSeconds());
        assertEquals(15, current.getAutoRestartSettings().emptyDelaySeconds());
    }

    @Test
    void defaultEntriesInstallMissingPlugins(@TempDir Path folder) throws IOException {
        UpdaterConfig config = new UpdaterConfig(LOGGER, folder);
        // only the core of the default list installs missing plugins, the own group has no such switch (User,
        // 2026-12-16)
        assertEquals(
                List.of("Geyser-Spigot", "floodgate", "ViaVersion", "ViaBackwards"),
                config.getPluginEntries().stream()
                        .filter(PluginEntry::installMissing)
                        .map(PluginEntry::plugin)
                        .toList());
        assertTrue(config.getOwnEntries().stream().noneMatch(PluginEntry::installMissing));
        String written = written(folder);
        assertTrue(written.contains("\"installMissing\": true"), written);
        assertTrue(written.contains("\"installMissing\": false"), written);
        UpdaterObject stored = new com.google.gson.Gson().fromJson(written, UpdaterObject.class);
        assertTrue(stored.getCyberente().stream().allMatch(entry -> entry.getInstallMissing() == null));
    }

    @Test
    void migrationInstallsMissingDefaultPluginsOnly(@TempDir Path folder) throws IOException {
        UpdaterConfig old = config(folder, """
                {"configVersion": 7,
                 "plugins": [{"plugin": "viaversion", "source": "modrinth", "project": "viaversion"},
                             {"plugin": "Geyser-Spigot", "source": "geysermc", "project": "geyser"},
                             {"plugin": "Chunky", "source": "modrinth", "project": "chunky"},
                             {"plugin": "Plan", "source": "modrinth", "project": "plan", "installMissing": false}]}
                """);
        // default entries (name in any case) true, own entries false, a set value stays
        assertEquals(
                List.of(true, true, false, false),
                old.getPluginEntries().stream().map(PluginEntry::installMissing).toList());
        assertEquals(UpdaterConfig.CONFIG_VERSION, old.getStorage().getConfigVersion());
        // a current file: an entry without the key is false
        UpdaterConfig current = config(folder, """
                {"configVersion": 8,
                 "plugins": [{"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion"}]}
                """);
        assertFalse(current.getPluginEntries().getFirst().installMissing());
        assertTrue(written(folder).contains("\"installMissing\": false"), written(folder));
    }

    @Test
    void migrationTurnsInstallMissingOffForTheOptionalDefaults(@TempDir Path folder) throws IOException {
        // 3.4.0 wrote true at every default entry; 9 keeps it only at the core (User, 2026-12-16)
        UpdaterConfig old = config(folder, """
                {"configVersion": 8,
                 "plugins": [{"plugin": "Geyser-Spigot", "source": "geysermc", "project": "geyser",
                              "installMissing": true},
                             {"plugin": "ViaBackwards", "source": "modrinth", "project": "viabackwards",
                              "installMissing": true},
                             {"plugin": "viarewind", "source": "modrinth", "project": "viarewind",
                              "installMissing": true},
                             {"plugin": "InteractionVisualizer", "source": "modrinth",
                              "project": "interactionvisualizer", "installMissing": true},
                             {"plugin": "NBTAPI", "source": "modrinth", "project": "nbtapi", "installMissing": true},
                             {"plugin": "Plan", "source": "modrinth", "project": "plan", "installMissing": true},
                             {"plugin": "BlueMap", "source": "modrinth", "project": "bluemap", "installMissing": true},
                             {"plugin": "Chunky", "source": "modrinth", "project": "chunky", "installMissing": true}]}
                """);
        assertEquals(
                List.of(true, true, false, false, false, false, false, true),
                old.getPluginEntries().stream().map(PluginEntry::installMissing).toList());
        assertTrue(written(folder).contains("\"configVersion\": " + UpdaterConfig.CONFIG_VERSION), written(folder));
        // a file that already has 9: a value set by command stays
        UpdaterConfig current = config(folder, """
                {"configVersion": 9,
                 "plugins": [{"plugin": "Plan", "source": "modrinth", "project": "plan", "installMissing": true}]}
                """);
        assertTrue(current.getPluginEntries().getFirst().installMissing());
    }

    @Test
    void migrationAddsTheServerSection(@TempDir Path folder) throws IOException {
        // 10 -> 11: server with preReleases [] (only stable builds); other values stay
        UpdaterConfig old = config(folder, """
                {"configVersion": 10, "enabled": true, "backupRetentionDays": 3}
                """);
        assertEquals(PreReleases.NONE, old.getServerPreReleases());
        String written = written(folder);
        assertTrue(written.contains("\"server\": {"), written);
        assertTrue(written.contains("\"configVersion\": " + UpdaterConfig.CONFIG_VERSION), written);
        assertTrue(written.contains("\"backupRetentionDays\": 3"), written);

        // a set channel stays; unknown kinds fall back to stable only
        assertEquals(
                PreReleases.of(PreReleases.Kind.BETA),
                config(folder, "{\"server\": {\"preReleases\": [\"beta\"]}}").getServerPreReleases());
        assertEquals(
                PreReleases.NONE,
                config(folder, "{\"server\": {\"preReleases\": [\"nightly\"]}}").getServerPreReleases());

        UpdaterConfig config = config(folder, "{\"configVersion\": 11}");
        assertTrue(config.setServerPreReleases(PreReleases.of(PreReleases.Kind.ALPHA)));
        assertFalse(config.setServerPreReleases(PreReleases.of(PreReleases.Kind.ALPHA)));
        config.save();
        assertTrue(written(folder).contains("\"alpha\""), written(folder));
    }

    @Test
    void migrationAddsSpaceOnce(@TempDir Path folder) throws IOException {
        // 11 -> 12: added behind the entries of the file, which stay as they are
        UpdaterConfig old = config(folder, """
                {"configVersion": 11, "cyberente": [
                  {"plugin": "CyberEnte", "source": "github", "repo": "keksgauner/minecraft-cyberente",
                   "asset": "CyberEnte-paper.jar", "autoUpdate": false}]}
                """);
        List<UpdaterObject.PluginOptions> own = old.getStorage().getCyberente();
        assertEquals(
                List.of("CyberEnte", "CyberEnte-Space"),
                own.stream().map(UpdaterObject.PluginOptions::getPlugin).toList());
        assertFalse(own.getFirst().getAutoUpdate());
        assertTrue(own.getLast().getAutoUpdate());

        // An own entry in the other group stays the only one; a removed one does not come back
        UpdaterConfig named = config(folder, """
                {"configVersion": 11, "plugins": [{"plugin": "cyberente-space", "source": "none"}], "cyberente": []}
                """);
        assertTrue(named.getStorage().getCyberente().isEmpty());
        assertTrue(config(folder, "{\"configVersion\": 12, \"cyberente\": []}")
                .getStorage()
                .getCyberente()
                .isEmpty());
    }

    @Test
    void migrationAddsTheBackupRetention(@TempDir Path folder) throws IOException {
        // 9 -> 10: the missing key gets its default 7 days
        UpdaterConfig old = config(folder, """
                {"configVersion": 9, "enabled": true, "checkIntervalMinutes": 60}
                """);
        assertEquals(Duration.ofDays(7), old.getBackupRetention());
        assertEquals(Duration.ofDays(7), old.getSettings().backupRetention());
        assertTrue(written(folder).contains("\"backupRetentionDays\": 7"), written(folder));
        assertTrue(written(folder).contains("\"configVersion\": " + UpdaterConfig.CONFIG_VERSION), written(folder));
        assertEquals(Duration.ofMinutes(60), old.getCheckInterval());
        // a set value stays; 0 = never delete; negative = default
        assertEquals(
                Duration.ofDays(30),
                config(folder, "{\"backupRetentionDays\": 30}").getBackupRetention());
        assertEquals(
                Duration.ZERO, config(folder, "{\"backupRetentionDays\": 0}").getBackupRetention());
        assertEquals(
                Duration.ofDays(7),
                config(folder, "{\"backupRetentionDays\": -3}").getBackupRetention());
    }

    @Test
    void entrySettingsShowEverySwitchOfTheEntry(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"configVersion": 10,
                 "plugins": [{"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion",
                              "notify": false, "preReleases": ["beta"], "useSecret": true, "secretKey": "x"},
                             {"plugin": "Mine", "source": "github", "repo": "a/b", "asset": "Mine-*.jar"}]}
                """);
        EntrySettings via = config.entrySettings("VIAVERSION").orElseThrow();
        assertEquals("ViaVersion", via.name());
        assertEquals(EntrySettings.Group.PLUGINS, via.group());
        assertEquals("modrinth viaversion", via.source());
        assertTrue(via.ignored());
        assertEquals(
                List.of(
                        "notify",
                        "autoUpdate",
                        "installMissing",
                        "preReleases",
                        "majorUpdates",
                        "requireChecksum",
                        "useSecret"),
                via.switches().stream().map(EntrySettings.Switch::name).toList());
        assertEquals(List.of("beta"), via.switches().get(3).kinds());
        assertEquals(
                "github a/b (Mine-*.jar)",
                config.entrySettings("mine").orElseThrow().source());
        // the own plugins have no installMissing
        EntrySettings own = config.entrySettings("cyberente").orElseThrow();
        assertEquals(EntrySettings.Group.CYBERENTE, own.group());
        assertTrue(own.switches().stream().noneMatch(entry -> entry.name().equals("installMissing")));
        EntrySettings pack =
                config.entrySettings(UpdaterConfig.RESOURCE_PACK_KEY).orElseThrow();
        assertEquals("github keksgauner/minecraft-cyberente-resource-pack", pack.source());
        assertTrue(pack.switches().stream().anyMatch(entry -> entry.name().equals("bedrock.autoUpdate")));
        assertTrue(config.entrySettings("nope").isEmpty());
    }

    @Test
    void commandSwitchesInstallMissing(@TempDir Path folder) throws IOException {
        UpdaterConfig config = new UpdaterConfig(LOGGER, folder);
        assertEquals(UpdaterConfig.Change.CHANGED, config.setInstallMissing("ViaRewind", true));
        assertEquals(UpdaterConfig.Change.UNCHANGED, config.setInstallMissing("viarewind", true));
        assertEquals(UpdaterConfig.Change.UNCHANGED, config.setInstallMissing("viaversion", true));
        // only entries of plugins: not CyberEnte, Extended or the resource pack
        assertEquals(UpdaterConfig.Change.UNKNOWN_ENTRY, config.setInstallMissing("cyberente", true));
        assertEquals(
                UpdaterConfig.Change.UNKNOWN_ENTRY, config.setInstallMissing(UpdaterConfig.RESOURCE_PACK_KEY, true));
        assertEquals(UpdaterConfig.Change.UNKNOWN_ENTRY, config.setInstallMissing("nope", true));
        assertEquals(
                List.of(
                        "geyser-spigot",
                        "floodgate",
                        "viaversion",
                        "viabackwards",
                        "viarewind",
                        "interactionvisualizer",
                        "nbtapi",
                        "plan",
                        "bluemap"),
                config.installMissingKeys());
        config.save();

        UpdaterConfig again = new UpdaterConfig(LOGGER, folder);
        assertTrue(again.getPluginEntries().stream()
                .filter(entry -> entry.plugin().equals("ViaRewind"))
                .allMatch(PluginEntry::installMissing));
        assertEquals(UpdaterConfig.Change.CHANGED, again.setInstallMissing(UpdaterConfig.ALL, false));
        assertTrue(again.getPluginEntries().stream().noneMatch(PluginEntry::installMissing));
        assertEquals(UpdaterConfig.Change.UNCHANGED, again.setInstallMissing(UpdaterConfig.ALL, false));
        assertTrue(again.getStorage().getCyberente().stream().allMatch(entry -> entry.getInstallMissing() == null));
    }

    @Test
    void migrationOnlyAddsMissingKeys(@TempDir Path folder) throws IOException {
        // 3.2.0 (no configVersion): set values stay, missing switches are written with their default
        UpdaterConfig old = config(folder, """
                {"enabled": false,
                 "plugins": [{"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion"},
                             {"plugin": "Plan", "source": "modrinth", "project": "plan", "autoUpdate": false,
                              "preReleases": false}],
                 "resourcePack": {"java": {"autoUpdate": false}}}
                """);
        assertEquals(
                List.of(true, false),
                old.getPluginEntries().stream().map(PluginEntry::autoUpdate).toList());
        assertEquals(
                List.of(PreReleases.NONE, PreReleases.NONE),
                old.getPluginEntries().stream().map(PluginEntry::preReleases).toList());
        assertFalse(old.getResourcePackSettings().java().autoUpdate());
        assertTrue(old.getResourcePackSettings().bedrock().autoUpdate());
        assertFalse(old.isEnabled());
        for (UpdaterObject.PluginOptions entry : UpdaterConfig.allEntries(old.getStorage())) {
            assertNotNull(entry.getNotify());
            assertNotNull(entry.getAutoUpdate());
            assertNotNull(entry.getPreReleases());
            assertNotNull(entry.getMajorUpdates());
            assertNotNull(entry.getRequireChecksum());
        }
        String written = written(folder);
        assertTrue(written.contains("\"configVersion\": " + UpdaterConfig.CONFIG_VERSION), written);
        assertTrue(written.contains("\"autoUpdate\": false"), written);
        assertFalse(written.contains("null"), written);
    }

    @Test
    void everySwitchIsWrittenAtEveryEntry(@TempDir Path folder) throws IOException {
        new UpdaterConfig(LOGGER, folder);
        UpdaterObject written = new com.google.gson.Gson().fromJson(written(folder), UpdaterObject.class);
        List<UpdaterObject.PluginOptions> entries = UpdaterConfig.allEntries(written);
        assertEquals(12, entries.size());
        for (UpdaterObject.PluginOptions entry : entries) {
            assertEquals(Boolean.TRUE, entry.getNotify(), entry.getPlugin());
            assertEquals(Boolean.TRUE, entry.getAutoUpdate(), entry.getPlugin());
            assertEquals(List.of(), entry.getPreReleases(), entry.getPlugin());
            assertEquals(Boolean.TRUE, entry.getMajorUpdates(), entry.getPlugin());
            assertEquals(Boolean.TRUE, entry.getRequireChecksum(), entry.getPlugin());
        }
        // a key deleted by hand comes back with its default, a set value stays
        Files.writeString(
                folder.resolve(UpdaterConfig.FILE_NAME),
                written(folder)
                        .replaceFirst("\"autoUpdate\": true,", "")
                        .replaceFirst("\"majorUpdates\": true", "\"majorUpdates\": false"),
                StandardCharsets.UTF_8);
        UpdaterConfig again = new UpdaterConfig(LOGGER, folder);
        UpdaterObject.PluginOptions first = again.getStorage().getCyberente().getFirst();
        assertEquals(Boolean.TRUE, first.getAutoUpdate());
        assertEquals(Boolean.FALSE, first.getMajorUpdates());
    }

    @Test
    void commandChangesTheSwitches(@TempDir Path folder) throws IOException {
        UpdaterConfig config = new UpdaterConfig(LOGGER, folder);
        assertTrue(config.setEnabled(true));
        assertFalse(config.setEnabled(true));
        assertTrue(config.setAutoRestart(UpdaterConfig.RestartSwitch.COUNTDOWN, true));
        assertFalse(config.setAutoRestart(UpdaterConfig.RestartSwitch.COUNTDOWN, true));
        assertEquals(
                UpdaterConfig.Change.CHANGED, config.change("viaversion", UpdaterConfig.Setting.AUTO_UPDATE, false));
        assertEquals(
                UpdaterConfig.Change.UNCHANGED, config.change("ViaVersion", UpdaterConfig.Setting.AUTO_UPDATE, false));
        assertEquals(
                UpdaterConfig.Change.CHANGED,
                config.setPreReleases("cyberente", PreReleases.of(PreReleases.Kind.BETA, PreReleases.Kind.RC)));
        assertEquals(
                UpdaterConfig.Change.UNCHANGED,
                config.setPreReleases("CyberEnte", PreReleases.of(PreReleases.Kind.RC, PreReleases.Kind.BETA)));
        assertEquals(UpdaterConfig.Change.CHANGED, config.change("plan", UpdaterConfig.Setting.NOTIFY, false));
        assertEquals(
                UpdaterConfig.Change.CHANGED, config.change("bluemap", UpdaterConfig.Setting.MAJOR_UPDATES, false));
        assertEquals(
                UpdaterConfig.Change.UNCHANGED, config.change("bluemap", UpdaterConfig.Setting.MAJOR_UPDATES, false));
        assertEquals(
                UpdaterConfig.Change.CHANGED,
                config.change(UpdaterConfig.RESOURCE_PACK_KEY, UpdaterConfig.Setting.AUTO_UPDATE, false));
        assertEquals(
                UpdaterConfig.Change.UNKNOWN_ENTRY, config.change("nope", UpdaterConfig.Setting.AUTO_UPDATE, true));
        assertEquals(
                UpdaterConfig.Change.CHANGED,
                config.change(UpdaterConfig.RESOURCE_PACK_KEY, UpdaterConfig.Setting.MAJOR_UPDATES, false));
        config.save();

        // Read back from the file like on the next start
        UpdaterConfig again = new UpdaterConfig(LOGGER, folder);
        assertTrue(again.isEnabled());
        assertEquals(new AutoRestartSettings(false, true, 180), again.getAutoRestartSettings());
        assertTrue(again.getPluginEntries().stream()
                .filter(entry -> entry.plugin().equals("ViaVersion"))
                .noneMatch(PluginEntry::autoUpdate));
        assertTrue(again.getPluginEntries().stream()
                .noneMatch(entry -> entry.plugin().equals("Plan")));
        assertEquals(
                PreReleases.of(PreReleases.Kind.BETA, PreReleases.Kind.RC),
                again.getOwnEntries().getFirst().preReleases());
        assertEquals(
                UpdaterConfig.Change.CHANGED,
                again.setPreReleases(UpdaterConfig.ALL, PreReleases.of(PreReleases.Kind.ANY)));
        assertEquals(
                PreReleases.of(PreReleases.Kind.ANY),
                again.getResourcePackSettings().preReleases());
        assertTrue(again.getPluginEntries().stream()
                .filter(entry -> entry.plugin().equals("BlueMap"))
                .noneMatch(PluginEntry::majorUpdates));
        assertTrue(again.getPluginEntries().stream()
                .filter(entry -> entry.plugin().equals("ViaVersion"))
                .allMatch(PluginEntry::majorUpdates));
        assertFalse(again.getResourcePackSettings().majorUpdates());
        // "all" sets every entry and the pack
        assertEquals(
                UpdaterConfig.Change.CHANGED, again.change(UpdaterConfig.ALL, UpdaterConfig.Setting.NOTIFY, false));
        assertTrue(again.getPluginEntries().isEmpty());
        assertFalse(again.getResourcePackSettings().enabled());
        again.change(UpdaterConfig.ALL, UpdaterConfig.Setting.NOTIFY, true);
        assertEquals(
                UpdaterConfig.Change.CHANGED, again.change(UpdaterConfig.ALL, UpdaterConfig.Setting.AUTO_UPDATE, true));
        assertTrue(again.getResourcePackSettings().autoUpdatesJava());
        assertTrue(again.getResourcePackSettings().autoUpdatesBedrock());
        assertTrue(again.entryKeys().containsAll(List.of("cyberente", "viaversion", "plan", "resourcepack")));

        assertEquals(
                UpdaterConfig.Change.CHANGED,
                again.change(UpdaterConfig.ALL, UpdaterConfig.Setting.AUTO_UPDATE, false));
        assertTrue(again.getPluginEntries().stream().noneMatch(PluginEntry::autoUpdate));
        assertFalse(again.getResourcePackSettings().autoUpdatesJava());
    }

    @Test
    void reloadFromFileSeesChangesByHand(@TempDir Path folder) throws IOException {
        UpdaterConfig config = new UpdaterConfig(LOGGER, folder);
        Files.writeString(
                folder.resolve(UpdaterConfig.FILE_NAME),
                "{\"configVersion\": 2, \"enabled\": true, \"checkIntervalMinutes\": 60}",
                StandardCharsets.UTF_8);
        config.reloadFromFile();
        assertTrue(config.isEnabled());
        assertEquals(Duration.ofMinutes(60), config.getCheckInterval());
    }

    @Test
    void autoUpdateAtTheEntriesAndInterval(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"enabled": true, "checkIntervalMinutes": 90, "checkOnStart": false,
                 "cyberente": [{"plugin": "CyberEnte", "source": "github", "repo": "keksgauner/minecraft-cyberente",
                                "asset": "CyberEnte-paper.jar", "autoUpdate": true}],
                 "plugins": [
                   {"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion", "autoUpdate": true,
                    "fileName": "ViaVersion.jar"},
                   {"plugin": "Plan", "source": "modrinth", "project": "plan", "enabled": false, "autoUpdate": true},
                   {"plugin": "BlueMap", "source": "modrinth", "project": "bluemap", "enabled": true,
                    "autoUpdate": false}
                 ],
                 "resourcePack": {"java": {"autoUpdate": false}, "bedrock": {"enabled": false}}}
                """);
        assertEquals(Duration.ofMinutes(90), config.getCheckInterval());
        assertFalse(config.isCheckOnStart());
        assertTrue(config.isEnabled());
        // Extended removed from the group: not updated; Space is new in version 12
        assertEquals(
                List.of("CyberEnte", "CyberEnte-Space"),
                config.getOwnEntries().stream().map(PluginEntry::plugin).toList());
        assertTrue(config.getOwnEntries().getFirst().autoUpdate());
        List<PluginEntry> entries = config.getPluginEntries();
        // "enabled": false = ignored
        assertEquals(
                List.of("ViaVersion", "BlueMap"),
                entries.stream().map(PluginEntry::plugin).toList());
        assertTrue(entries.get(0).autoUpdate());
        assertEquals("ViaVersion.jar", entries.get(0).fileName());
        assertFalse(entries.get(1).autoUpdate());
        ResourcePackSettings pack = config.getResourcePackSettings();
        assertTrue(pack.sendsJava());
        assertFalse(pack.autoUpdatesJava());
        assertFalse(pack.usesBedrock());
        assertFalse(pack.autoUpdatesBedrock());
        assertEquals(
                Duration.ZERO, config(folder, "{\"checkIntervalMinutes\": -3}").getCheckInterval());
        assertEquals(
                Duration.ZERO, config(folder, "{\"checkIntervalMinutes\": 0}").getCheckInterval());
    }

    @Test
    void missingKeysAreCompletedAndOwnListsKept(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"notify": false, "plugins": [
                  {"plugin": "ViaVersion", "source": "modrinth", "project": "viaversion"},
                  {"plugin": "Kaputt", "source": "ftp"}
                ]}
                """);
        assertFalse(config.isNotify());
        assertEquals(
                List.of("ViaVersion"),
                config.getPluginEntries().stream().map(PluginEntry::plugin).toList());
        String written = written(folder);
        assertTrue(written.contains("\"resourcePack\""), written);
        assertTrue(written.contains("\"geyserFolder\": \"plugins/Geyser-Spigot\""), written);
        assertTrue(written.contains("\"checkIntervalMinutes\": 480"), written);
        assertTrue(written.contains("\"checkOnStart\": true"), written);
        // "enabled" is the first key, above "notify"
        assertTrue(written.indexOf("\"enabled\": false") < written.indexOf("\"notify\""), written);
        assertTrue(written.contains("CyberEnte-Extended-paper.jar"), written);
        assertTrue(written.contains("\"bedrock\""), written);
        assertFalse(written.contains("BlueMap"), written);
        // Unset optional fields are not written as null
        assertFalse(written.contains("null"), written);
    }

    @Test
    void oddPackValuesFallBack(@TempDir Path folder) throws IOException {
        UpdaterConfig config = config(folder, """
                {"resourcePack": {"enabled": true, "repo": "kein repo", "java": {"required": true},
                 "bedrock": {"geyserFolder": " "}}}
                """);
        ResourcePackSettings pack = config.getResourcePackSettings();
        assertEquals("keksgauner/minecraft-cyberente-resource-pack", pack.repository());
        assertTrue(pack.java().required());
        assertTrue(pack.java().enabled());
        assertEquals(Path.of("plugins", "Geyser-Spigot"), pack.bedrock().geyserFolder());
        UpdaterConfig off = config(folder, "{\"resourcePack\": {\"java\": {\"enabled\": false}}}");
        assertFalse(off.getResourcePackSettings().sendsJava());
        assertFalse(off.getResourcePackSettings().autoUpdatesJava());
        UpdaterConfig nothing = config(folder, "{\"resourcePack\": {\"enabled\": false}}");
        assertFalse(nothing.getResourcePackSettings().usesBedrock());
    }
}
