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
package de.datenente.cyberente.configuration.mappings;

import com.google.gson.annotations.JsonAdapter;
import de.datenente.cyberente.restart.AutoRestartSettings;
import de.datenente.cyberente.updater.UpdateTargets;
import de.datenente.cyberente.updater.pack.ResourcePackSettings;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * {@code plugins/CyberEnte/updater.json}. Gson keeps the defaults below for keys missing in the file; the file is
 * saved once on start, so new keys show up. Changes need a restart, except those made with
 * {@code /cyberente update enable|disable|notify|autoupdate|installmissing|prereleases|majorupdates|autorestart}.
 */
@Getter
@Setter
public class UpdaterObject {
    /** {@code backupRetentionDays} of a new file and for unusable values. */
    public static final int DEFAULT_BACKUP_RETENTION_DAYS = 7;

    // Version of the file layout; older files are migrated on start (UpdaterConfig#migrate). Not to be changed by hand
    int configVersion = 0;
    // The whole updater: checks, installations and the resource pack. Off by default
    boolean enabled = false;
    // true = OPs (cyberente.update) get the notices on join and while online; false = only the console
    boolean notify = true;
    // Check on the plugin start
    boolean checkOnStart = true;
    // Minutes between automatic checks; 0 = no periodic check (default 480 = 8 hours)
    int checkIntervalMinutes = 480;
    // Days copies in plugins/CyberEnte/backup are kept; the newest copy of every file always stays; 0 = never deleted
    int backupRetentionDays = DEFAULT_BACKUP_RETENTION_DAYS;
    // CyberEnte, CyberEnte-Extended and CyberEnte-Space (same fields as plugins, versions compared strictly); never
    // installed when missing
    List<PluginOptions> cyberente = PluginOptions.own();
    // Other plugins: checked on start and every checkIntervalMinutes, installed automatically (autoUpdate, default
    // true) or on /cyberente update install. Not installed ones are skipped, unless installMissing is true.
    List<PluginOptions> plugins = PluginOptions.defaults();
    // The CyberEnte resource pack (Java: sent on join, Bedrock: files for Geyser)
    ResourcePackOptions resourcePack = new ResourcePackOptions();
    // The server software (Paper or Folia): only updated by command (/cyberente update server), never on its own
    ServerOptions server = new ServerOptions();
    // Restart the server on its own after automatic installations (off by default)
    AutoRestartOptions autoRestart = new AutoRestartOptions();

    /**
     * One entry of {@code plugins}; {@code null} fields are left out of the file. The switches are always written
     * ({@link #fillDefaults}), the source fields only where used.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class PluginOptions {
        // Exact plugin name
        String plugin;
        // modrinth | github | geysermc | url | none
        String source;
        // Modrinth slug (modrinth), geyser or floodgate (geysermc)
        String project;
        // owner/name (github)
        String repo;
        // File name pattern of the release file, e.g. "Example-*.jar" (github)
        String asset;
        // Modrinth loaders, default ["paper"]
        List<String> loaders;
        // Modrinth version types, default ["release"]
        List<String> versionTypes;
        // Version 3 and older, migrated to notify and removed on start
        Boolean enabled;
        // Check and report this entry; false = ignored: not checked, not reported, not installed (default true)
        Boolean notify;
        // true = installed after a check without a command; false = only with /cyberente update install (default true)
        Boolean autoUpdate;
        // Only in plugins: true = installed from its source when it is not on the server, like an update (autoUpdate
        // or /cyberente update install); false = not installed ones are skipped (default false; true at Geyser,
        // Floodgate, ViaVersion and ViaBackwards)
        Boolean installMissing;
        // Kinds of pre-releases offered besides stable releases: alpha, beta, rc, snapshot, any (default [] = only
        // stable releases). GitHub: by tag suffix; Modrinth: alpha/beta add those version types
        @JsonAdapter(PreReleasesAdapter.class)
        List<String> preReleases;
        // true = a newer major version is installed too; false = only reported (default true)
        Boolean majorUpdates;
        // Download page for manual updates (none)
        String page;
        // Optional: name of the jar in plugins/ after an update, e.g. "ViaVersion.jar" (default: keep the name)
        String fileName;
        // true = log in with the secret secretKey from updater.secrets (github, modrinth, url)
        Boolean useSecret;
        // Key of the secret in updater.secrets; stays in the file when useSecret is false
        String secretKey;
        // https link to the jar (url)
        String url;
        // https link to a file with the SHA-256/SHA-512 of the jar (url, optional)
        String checksumUrl;
        // SHA-256/SHA-512 of the jar in hex (url, optional)
        String checksum;
        // false = installable without a published checksum: downloaded, hashed by the plugin and installed (default
        // true)
        Boolean requireChecksum;

        /** Writes every missing switch with its default; set values stay. */
        public void fillDefaults() {
            if (this.notify == null) this.notify = true;
            if (this.autoUpdate == null) this.autoUpdate = true;
            if (this.preReleases == null) this.preReleases = new ArrayList<>();
            if (this.majorUpdates == null) this.majorUpdates = true;
            if (this.requireChecksum == null) this.requireChecksum = true;
        }

        static PluginOptions github(String plugin, String repo, String asset) {
            PluginOptions options = new PluginOptions();
            options.plugin = plugin;
            options.source = "github";
            options.repo = repo;
            options.asset = asset;
            options.fillDefaults();
            return options;
        }

        /** CyberEnte, CyberEnte-Extended and CyberEnte-Space over their GitHub releases. */
        static List<PluginOptions> own() {
            List<PluginOptions> plugins = new ArrayList<>();
            plugins.add(github(UpdateTargets.PLUGIN_NAME, UpdateTargets.PLUGIN_REPOSITORY, UpdateTargets.PLUGIN_ASSET));
            plugins.add(github(
                    UpdateTargets.EXTENDED_NAME, UpdateTargets.EXTENDED_REPOSITORY, UpdateTargets.EXTENDED_ASSET));
            plugins.add(space());
            return plugins;
        }

        /** CyberEnte-Space: updated where it is installed. */
        public static PluginOptions space() {
            return github(UpdateTargets.SPACE_NAME, UpdateTargets.SPACE_REPOSITORY, UpdateTargets.SPACE_ASSET);
        }

        /** Writes {@code installMissing} with its default (false) if missing; only for entries of {@code plugins}. */
        public void fillInstallMissing() {
            if (this.installMissing == null) this.installMissing = false;
        }

        static PluginOptions modrinth(String plugin, String project, boolean installMissing) {
            PluginOptions options = new PluginOptions();
            options.plugin = plugin;
            options.source = "modrinth";
            options.project = project;
            options.installMissing = installMissing;
            options.fillDefaults();
            return options;
        }

        static PluginOptions geysermc(String plugin, String project) {
            PluginOptions options = new PluginOptions();
            options.plugin = plugin;
            options.source = "geysermc";
            options.project = project;
            options.installMissing = true;
            options.fillDefaults();
            return options;
        }

        /**
         * The plugins of the CyberEnte server; Geyser and Floodgate over the GeyserMC download API. Only the core
         * (Geyser, Floodgate, ViaVersion, ViaBackwards) has {@code installMissing}, the others are installed only
         * when they are already there (User, 2026-12-16).
         */
        public static List<PluginOptions> defaults() {
            List<PluginOptions> plugins = new ArrayList<>();
            plugins.add(geysermc("Geyser-Spigot", "geyser"));
            plugins.add(geysermc("floodgate", "floodgate"));
            plugins.add(modrinth("ViaVersion", "viaversion", true));
            plugins.add(modrinth("ViaBackwards", "viabackwards", true));
            plugins.add(modrinth("ViaRewind", "viarewind", false));
            plugins.add(modrinth("InteractionVisualizer", "interactionvisualizer", false));
            plugins.add(modrinth("NBTAPI", "nbtapi", false));
            plugins.add(modrinth("Plan", "plan", false));
            plugins.add(modrinth("BlueMap", "bluemap", false));
            return plugins;
        }
    }

    /** {@code resourcePack}. */
    @Getter
    @Setter
    public static class ResourcePackOptions {
        // Version 3 and older, migrated to notify and removed on start
        Boolean enabled;
        // Check, report and install the pack at all (false = also not sent to Java players)
        boolean notify = true;
        // GitHub repository with the pack releases
        String repo = "keksgauner/minecraft-cyberente-resource-pack";
        // Kinds of pack pre-releases offered as well: alpha, beta, rc, snapshot, any (default [] = only stable)
        @JsonAdapter(PreReleasesAdapter.class)
        List<String> preReleases = new ArrayList<>();
        // Also a pack with a newer major version than CyberEnte; false = only reported
        boolean majorUpdates = true;
        // Java pack: sent by the plugin on join
        JavaOptions java = new JavaOptions();
        // Bedrock pack and mappings for Geyser
        BedrockOptions bedrock = new BedrockOptions();
    }

    /** {@code resourcePack.java}. */
    @Getter
    @Setter
    public static class JavaOptions {
        // Install the Java pack and send it to Java players on join (false e.g. if it comes from server.properties)
        boolean enabled = true;
        // Activate a new Java pack after a check without a command
        boolean autoUpdate = true;
        // Java players have to accept the pack (the client disconnects otherwise)
        boolean required = false;
        // The question on the client before the download (MiniMessage, one entry per line)
        List<String> prompt = new ArrayList<>(ResourcePackSettings.DEFAULT_PROMPT);
    }

    /** {@code resourcePack.bedrock}. */
    @Getter
    @Setter
    public static class BedrockOptions {
        // Install the Bedrock pack and the mappings into Geyser's folders
        boolean enabled = true;
        // Install new Bedrock files after a check without a command (active after the next restart)
        boolean autoUpdate = true;
        // Geyser's folder; the Bedrock pack goes into packs/, the mappings into custom_mappings/
        String geyserFolder = "plugins/Geyser-Spigot";
    }

    /** {@code server}: the server software, updated only by command (ADR-034). */
    @Getter
    @Setter
    public static class ServerOptions {
        // Builds offered besides stable ones: beta, alpha, any (default [] = only stable builds; rc and snapshot
        // have no channel in the PaperMC download API)
        @JsonAdapter(PreReleasesAdapter.class)
        List<String> preReleases = new ArrayList<>();
    }

    /**
     * {@code autoRestart}: restarts after automatic installations that need one. {@code enabled} and {@code when} are
     * the layout of version 2; they are migrated and removed on start ({@code null} fields are not written).
     */
    @Getter
    @Setter
    public static class AutoRestartOptions {
        // Restart when no player has been online for emptyDelaySeconds (default false)
        boolean emptyServer = false;
        // Seconds the server has to stay empty before it restarts (0-3600, default 60); a player who joins resets it
        int emptyDelaySeconds = AutoRestartSettings.DEFAULT_EMPTY_DELAY_SECONDS;
        // Restart after an announced countdown while players are online (default false)
        boolean countdown = false;
        // Length of the countdown in seconds (1-3600, default 180)
        int countdownSeconds = AutoRestartSettings.DEFAULT_COUNTDOWN_SECONDS;
        // Version 2 only, replaced by emptyServer and countdown
        Boolean enabled;
        // Version 2 only: empty | countdown
        String when;
    }
}
