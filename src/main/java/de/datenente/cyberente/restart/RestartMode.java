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
package de.datenente.cyberente.restart;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jspecify.annotations.Nullable;

/**
 * {@code restart.mode} in storage.json: how {@code /cyberente restart} ends the server.
 */
public enum RestartMode {
    /** Restart script from {@code spigot.yml} if it is set and exists, otherwise stop. */
    AUTO,
    /** Always {@code Bukkit.restart()} (the server stops if no restart script is set up). */
    RESTART,
    /** Always stop; a host panel or service restarts the server (default). */
    STOP;

    /** Separates the script from its arguments. */
    static final String WHITE_SPACE = "\\s+";

    /** {@code settings.restart-script} in spigot.yml, read as section and key. */
    static final String SETTINGS_SECTION = "settings";

    static final String RESTART_SCRIPT = "restart-script";

    /** Empty for unknown values. */
    public static Optional<RestartMode> parse(@Nullable String text) {
        if (text == null) return Optional.empty();
        String wanted = text.trim().toUpperCase(Locale.ROOT);
        for (RestartMode mode : values()) {
            if (mode.name().equals(wanted)) return Optional.of(mode);
        }
        return Optional.empty();
    }

    /** True if the server restarts through the restart script, false if it only stops. */
    public boolean usesRestartScript(boolean scriptExists) {
        return switch (this) {
            case AUTO -> scriptExists;
            case RESTART -> true;
            case STOP -> false;
        };
    }

    /**
     * True if {@code settings.restart-script} from spigot.yml names an existing file; like Spigot only the first
     * word counts (the rest are arguments). Relative paths start in the server folder.
     */
    public static boolean scriptExists(@Nullable String setting, Path serverFolder) {
        if (setting == null || setting.isBlank()) return false;
        String script = setting.trim().split(WHITE_SPACE)[0];
        try {
            return Files.isRegularFile(serverFolder.resolve(script));
        } catch (InvalidPathException ex) {
            // Not a usable path: no script
            return false;
        }
    }

    /** {@code settings.restart-script} from a spigot.yml; {@code null} if missing. Blocking I/O. */
    public static @Nullable String restartScript(Path spigotYml) {
        if (!Files.isRegularFile(spigotYml)) return null;
        ConfigurationSection settings =
                YamlConfiguration.loadConfiguration(spigotYml.toFile()).getConfigurationSection(SETTINGS_SECTION);
        return settings == null ? null : settings.getString(RESTART_SCRIPT);
    }
}
