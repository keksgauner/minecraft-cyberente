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
package de.datenente.cyberente.updater.server;

import de.datenente.cyberente.restart.CriticalWork;
import de.datenente.cyberente.updater.PreReleases;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.Nullable;

/**
 * Updates the server software, Paper or Folia, only by command (ADR-034): never on its own, not after a check and
 * not by a timer. {@link #check} looks up the newest build of the running Minecraft version and the newer versions
 * ({@link FillApi}); {@link #install} installs the newest build of the running version (patch) or, after a warning
 * and {@code confirm}, of a newer version ({@link ServerInstaller}). The new jar runs after the next start; there is
 * no automatic restart.
 *
 * <p>No Bukkit API here: the commands ({@code ServerCommands}) run this on the async scheduler. One run at a time
 * ({@link #lock}).
 */
public final class ServerUpdates {

    /** At most this many newer Minecraft versions are looked up (one request each). */
    static final int MAX_NEWER_VERSIONS = 5;

    /** Pre-release Minecraft versions ({@code 26.4-rc-1}) have a dash; listed only with alpha builds allowed. */
    static final char PRE_RELEASE_MARK = '-';

    /**
     * What the command needs from {@code updater.json} at the moment of the run.
     *
     * @param preReleases {@code server.preReleases}
     */
    public record Settings(PreReleases preReleases) {}

    final Logger logger;
    final @Nullable ServerPlatform platform;
    final FillApi api;
    final ServerInstaller installer;
    final CriticalWork critical;
    final Supplier<Settings> settings;
    final Supplier<Optional<Path>> runningJar;

    /** One check or installation at a time. */
    final Object lock = new Object();

    volatile boolean stopped;
    /** The last check, for {@code info} and tab completion. */
    volatile @Nullable ServerCheck lastCheck;
    /** What was installed since the start (e.g. {@code Paper 26.3 Build 277}); waits for the next start. */
    volatile @Nullable String pending;

    /**
     * @param platform the running platform; {@code null} if it is not Paper or Folia (then nothing is checked)
     * @param api the download API for the project of {@code platform}
     */
    public ServerUpdates(
            Logger logger,
            @Nullable ServerPlatform platform,
            FillApi api,
            ServerInstaller installer,
            CriticalWork critical,
            Supplier<Settings> settings,
            Supplier<Optional<Path>> runningJar) {
        this.logger = logger;
        this.platform = platform;
        this.api = api;
        this.installer = installer;
        this.critical = critical;
        this.settings = settings;
        this.runningJar = runningJar;
    }

    public void stop() {
        this.stopped = true;
        this.installer.stop();
        this.api.close();
    }

    public Optional<ServerPlatform> platform() {
        return Optional.ofNullable(this.platform);
    }

    public Optional<ServerCheck> lastCheck() {
        return Optional.ofNullable(this.lastCheck);
    }

    public Optional<String> pending() {
        return Optional.ofNullable(this.pending);
    }

    /** Versions for tab completion: the running one and the newer ones with a build, from the last check. */
    public List<String> versions() {
        List<String> versions = new ArrayList<>();
        if (this.platform != null) versions.add(this.platform.minecraftVersion());
        ServerCheck last = this.lastCheck;
        if (last != null) versions.addAll(last.installableVersions());
        return versions;
    }

    // region Check
    /**
     * The newest build of the running version and the newer versions (up to {@link #MAX_NEWER_VERSIONS}), each with
     * its newest build in the allowed channels. Blocking HTTP.
     *
     * @throws IllegalStateException if the platform is not supported
     */
    public ServerCheck check() throws IOException {
        ServerPlatform running = requirePlatform();
        Set<ServerChannel> channels = channels();
        synchronized (this.lock) {
            List<ServerBuild> same = this.api.builds(running.minecraftVersion());
            ServerChannel runningChannel = same.stream()
                    .filter(build -> running.build() != null && build.id() == running.build())
                    .map(ServerBuild::channel)
                    .findFirst()
                    .orElse(null);
            List<ServerCheck.Offer> newer = new ArrayList<>();
            for (String version : newerVersions(this.api.versions(), running.minecraftVersion(), channels)) {
                if (this.stopped) break;
                newer.add(new ServerCheck.Offer(
                        version,
                        FillApi.newest(this.api.builds(version), channels).orElse(null)));
            }
            ServerCheck check = new ServerCheck(
                    running,
                    this.runningJar.get().orElse(null),
                    channels,
                    runningChannel,
                    FillApi.newest(same, channels).orElse(null),
                    newer,
                    Instant.now());
            this.lastCheck = check;
            return check;
        }
    }

    /**
     * The versions above {@code current} in the list of the API (newest first): at most {@link #MAX_NEWER_VERSIONS},
     * pre-release Minecraft versions only with alpha builds allowed. Empty if the API does not list {@code current}.
     */
    static List<String> newerVersions(List<String> versions, String current, Set<ServerChannel> channels) {
        int index = versions.indexOf(current);
        if (index < 0) return List.of();
        boolean preReleases = channels.contains(ServerChannel.ALPHA);
        List<String> newer = versions.subList(0, index).stream()
                .filter(version -> preReleases || version.indexOf(PRE_RELEASE_MARK) < 0)
                .toList();
        return newer.subList(Math.max(0, newer.size() - MAX_NEWER_VERSIONS), newer.size());
    }
    // endregion

    // region Install
    /**
     * Installs the newest allowed build of {@code version} ({@code null} or the running version = patch). Another
     * version needs {@code confirmed}, otherwise the answer is {@link ServerInstall.Kind#CONFIRM} with the build;
     * older versions are refused. Blocking HTTP and file I/O.
     *
     * @throws IllegalStateException if the platform is not supported
     */
    public ServerInstall install(@Nullable String version, boolean confirmed) throws IOException {
        ServerPlatform running = requirePlatform();
        String target = version == null ? running.minecraftVersion() : version.toLowerCase(Locale.ROOT);
        Set<ServerChannel> channels = channels();
        synchronized (this.lock) {
            if (this.stopped) return ServerInstall.of(ServerInstall.Kind.STOPPED, target, null);
            boolean patch = target.equals(running.minecraftVersion());
            if (!patch) {
                Optional<ServerInstall> refused = refuseVersion(target, running);
                if (refused.isPresent()) return refused.get();
            }
            Optional<ServerBuild> newest = FillApi.newest(this.api.builds(target), channels);
            if (newest.isEmpty()) return ServerInstall.of(ServerInstall.Kind.NO_BUILD, target, null);
            ServerBuild build = newest.get();
            if (patch && running.build() != null && build.id() <= running.build()) {
                return ServerInstall.of(ServerInstall.Kind.UP_TO_DATE, target, build);
            }
            if (!patch && !confirmed) return ServerInstall.of(ServerInstall.Kind.CONFIRM, target, build);
            Optional<Path> jar = this.runningJar.get();
            if (jar.isEmpty()) return ServerInstall.of(ServerInstall.Kind.NO_JAR, target, build);
            return put(build, jar.get(), running);
        }
    }

    /** Unknown or older versions; empty if {@code target} is newer than the running one. */
    Optional<ServerInstall> refuseVersion(String target, ServerPlatform running) throws IOException {
        if (!FillApi.VERSION.matcher(target).matches()) {
            return Optional.of(new ServerInstall(ServerInstall.Kind.UNKNOWN_VERSION, target, null, ""));
        }
        List<String> versions = this.api.versions();
        int wanted = versions.indexOf(target);
        if (wanted < 0) {
            String known = String.join(", ", newerVersions(versions, running.minecraftVersion(), channels()));
            return Optional.of(new ServerInstall(ServerInstall.Kind.UNKNOWN_VERSION, target, null, known));
        }
        int current = versions.indexOf(running.minecraftVersion());
        if (current >= 0 && wanted > current)
            return Optional.of(ServerInstall.of(ServerInstall.Kind.OLDER, target, null));
        return Optional.empty();
    }

    ServerInstall put(ServerBuild build, Path jar, ServerPlatform running) throws IOException {
        ServerInstaller.Result result;
        try (CriticalWork.Ticket ignored = this.critical.begin("server software installation")) {
            result = this.installer.install(build, jar, running);
        }
        ServerInstall.Kind kind = switch (result) {
            case INSTALLED -> ServerInstall.Kind.INSTALLED;
            case ALREADY_PRESENT -> ServerInstall.Kind.UP_TO_DATE;
            case LOCKED -> ServerInstall.Kind.LOCKED;
            case CHECKSUM_MISMATCH -> ServerInstall.Kind.CHECKSUM_MISMATCH;
            case STOPPED -> ServerInstall.Kind.STOPPED;
        };
        if (kind == ServerInstall.Kind.INSTALLED) this.pending = running.name() + " " + build.text();
        return ServerInstall.of(kind, build.version(), build);
    }
    // endregion

    ServerPlatform requirePlatform() {
        if (this.platform == null) throw new IllegalStateException("Server software is not Paper or Folia");
        return this.platform;
    }

    /** The allowed channels; unknown kinds were already reported when the file was read. */
    Set<ServerChannel> channels() {
        return ServerChannel.allowed(this.settings.get().preReleases());
    }

    /** Logs a failed run (not after the plugin was disabled: the HTTP client is shut down on purpose). */
    public void logFailure(String what, Exception ex) {
        if (!this.stopped) this.logger.log(Level.WARNING, "Server software " + what + " failed", ex);
    }

    public boolean isStopped() {
        return this.stopped;
    }
}
