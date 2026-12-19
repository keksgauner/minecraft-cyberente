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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.datenente.cyberente.configuration.mappings.PluginObject;
import de.datenente.cyberente.restart.Countdown;
import de.datenente.cyberente.restart.RestartMode;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import de.datenente.cyberente.vehicles.HornKind;
import de.datenente.cyberente.vehicles.HornTune;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * {@code plugins/CyberEnte/config.json}: limits, times and switches a server admin may change (ADR-035). Read on
 * start; values outside their range are clamped (logged once), the file keeps what was written. The feature switches,
 * the flag limits and {@code restart.mode} were in {@code storage.json} up to 3.7.0: a file without
 * {@code configVersion} takes them from there once ({@link #migrateFromStorage}).
 */
public class PluginConfig extends JsonDocument<PluginObject> {

    public static final String FILE_NAME = "config.json";

    /** Layout of the file. 1: first version (3.8.0). */
    public static final int CONFIG_VERSION = 1;

    /** Up to 3.7.0 the switches and flag limits were here. */
    static final String STORAGE_FILE = "storage.json";

    // region Ranges
    static final int MAX_FLAGS_PER_CHUNK = 256;
    static final int MAX_FLAG_DISPLAYS = 1024;
    static final int MAX_FLAG_UPDATE_PERIOD = 20;
    static final int MIN_DESIGN_SIZE = 8;
    static final int MAX_DESIGN_SIZE = 256;
    static final double MIN_FLAG_LENGTH = 1.0;
    static final double MAX_FLAG_LENGTH = 32.0;
    static final double MIN_FLAG_HEIGHT = 0.5;
    static final double MAX_FLAG_HEIGHT = 32.0;
    static final double MIN_SPEED_KMH = 1.0;
    static final double MAX_SPEED_KMH = 100.0;
    static final double MIN_HORN_VOLUME = 0.1;
    static final double MAX_HORN_VOLUME = 4.0;
    static final int MAX_HORN_NOTES = 32;
    static final int MAX_NOTE_TICKS = 20;
    /** A horn sequence may last at most 5 seconds. */
    static final int MAX_HORN_TICKS = 100;
    /** A namespaced sound key like {@code minecraft:block.note_block.pling}. */
    static final Pattern SOUND_KEY = Pattern.compile("([a-z0-9_.-]+:)?[a-z0-9_./-]+");

    static final int MAX_HOMES = 100;
    static final int MIN_AFK_SECONDS = 30;
    static final int MAX_AFK_SECONDS = 86_400;
    static final int MAX_COOLDOWN_SECONDS = 3600;
    static final int MAX_IMAGE_WIDTH = 120;
    static final int MAX_IMAGE_HEIGHT = 80;
    static final int MAX_SIGN_RANGE = 16;
    static final int MAX_DROP_CHEST_RANGE = 32;
    static final int MAX_TOP_LIMIT = 50;
    static final int MIN_TPA_TIMEOUT_SECONDS = 10;
    static final int MAX_TPA_TIMEOUT_SECONDS = 600;
    static final int MAX_TPA_COOLDOWN_SECONDS = 600;
    static final int MAX_TPA_WARMUP_SECONDS = 30;
    // endregion

    /** Section prefixes for log keys: a dotted lower-case literal would count as a message key (MessagesTest). */
    static final String RESTART = "restart.";

    static final String SIGN = "sign.";

    static final String VEHICLE = "vehicle.";

    static final String HORNS = VEHICLE + "horns.";

    /** Keys already warned about, so a clamped value is logged once and not on every read. */
    final Set<String> warned = ConcurrentHashMap.newKeySet();

    public PluginConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, dataDirectory, PluginObject.class, FILE_NAME);
    }

    @Override
    public void loadContent() {
        if (this.getStorage() == null) return;
        if (this.getStorage().getConfigVersion() < 1) migrateFromStorage();
        fillDefaults(this.getStorage());
        this.getStorage()
                .setConfigVersion(Math.max(CONFIG_VERSION, this.getStorage().getConfigVersion()));
        // Save once so keys added in newer versions show up in the file
        this.save();
    }

    // region Migration
    /**
     * Takes the values that were in {@code storage.json} up to 3.7.0 ({@code chickenRewardEnabled},
     * {@code cheatBlockEnabled}, {@code deathMessagesEnabled}, {@code flagMaxPerChunk}, {@code flagMaxDisplays},
     * {@code flagUpdatePeriod}, {@code restart.mode}). Missing keys keep their default. {@code storage.json} drops
     * them on its next save. Must run before {@link StorageConfig} is created.
     */
    void migrateFromStorage() {
        Optional<JsonObject> storage =
                JsonFiles.file(this.getDataDirectory().resolve(STORAGE_FILE), this.getPluginLogger());
        if (storage.isEmpty()) return;
        JsonObject old = storage.get();
        PluginObject config = this.getStorage();
        if (config.getFeatures() == null) config.setFeatures(new PluginObject.Features());
        if (config.getFlags() == null) config.setFlags(new PluginObject.Flags());
        if (config.getRestart() == null) config.setRestart(new PluginObject.Restart());
        PluginObject.Features features = config.getFeatures();
        PluginObject.Flags flags = config.getFlags();
        int taken = 0;
        taken += copy(old, "chickenRewardEnabled", value -> features.setChickenReward(value.getAsBoolean()));
        taken += copy(old, "cheatBlockEnabled", value -> features.setCheatBlock(value.getAsBoolean()));
        taken += copy(old, "deathMessagesEnabled", value -> features.setDeathMessages(value.getAsBoolean()));
        taken += copy(old, "flagMaxPerChunk", value -> flags.setMaxPerChunk(value.getAsInt()));
        taken += copy(old, "flagMaxDisplays", value -> flags.setMaxDisplays(value.getAsInt()));
        taken += copy(old, "flagUpdatePeriod", value -> flags.setUpdatePeriod(value.getAsInt()));
        JsonElement restart = old.get("restart");
        if (restart != null && restart.isJsonObject()) {
            taken += copy(
                    restart.getAsJsonObject(),
                    "mode",
                    value -> config.getRestart().setMode(value.getAsString()));
        }
        if (taken > 0) {
            this.getPluginLogger()
                    .info("Moved " + taken + " settings from " + STORAGE_FILE + " to " + FILE_NAME
                            + " (they are removed from " + STORAGE_FILE + ")");
        }
    }

    /** Hands a primitive value of {@code key} to {@code target}; 1 if taken, 0 if missing or unusable. */
    int copy(JsonObject from, String key, Consumer<JsonPrimitive> target) {
        JsonElement value = from.get(key);
        if (value == null || !value.isJsonPrimitive()) return 0;
        try {
            target.accept(value.getAsJsonPrimitive());
            return 1;
        } catch (RuntimeException ex) {
            this.getPluginLogger().warning("Ignoring " + key + " from " + STORAGE_FILE + ": " + value);
            return 0;
        }
    }

    /** Sections set to {@code null} in the file get their defaults. */
    static void fillDefaults(PluginObject config) {
        if (config.getFeatures() == null) config.setFeatures(new PluginObject.Features());
        if (config.getRestart() == null) config.setRestart(new PluginObject.Restart());
        if (config.getFlags() == null) config.setFlags(new PluginObject.Flags());
        if (config.getVehicle() == null) config.setVehicle(new PluginObject.Vehicle());
        PluginObject.Vehicle vehicle = config.getVehicle();
        if (vehicle.getHorns() == null) vehicle.setHorns(new PluginObject.Horns());
        PluginObject.Horns horns = vehicle.getHorns();
        PluginObject.Horns defaultHorns = new PluginObject.Horns();
        if (horns.getClassic() == null) horns.setClassic(defaultHorns.getClassic());
        if (horns.getMelody() == null) horns.setMelody(defaultHorns.getMelody());
        if (horns.getSiren() == null) horns.setSiren(defaultHorns.getSiren());
        if (horns.getTruck() == null) horns.setTruck(defaultHorns.getTruck());
        if (horns.getBell() == null) horns.setBell(defaultHorns.getBell());
        if (horns.getBoat() == null) horns.setBoat(defaultHorns.getBoat());
        if (config.getHomes() == null) config.setHomes(new PluginObject.Homes());
        if (config.getAfk() == null) config.setAfk(new PluginObject.Afk());
        if (config.getChatImage() == null) config.setChatImage(new PluginObject.ChatImage());
        if (config.getSign() == null) config.setSign(new PluginObject.Sign());
        if (config.getDropChest() == null) config.setDropChest(new PluginObject.DropChest());
        if (config.getStats() == null) config.setStats(new PluginObject.Stats());
        if (config.getTeleport() == null) config.setTeleport(new PluginObject.Teleport());
        if (config.getVanish() == null) config.setVanish(new PluginObject.Vanish());
    }
    // endregion

    // region Features
    public boolean isChickenRewardEnabled() {
        return this.getStorage().getFeatures().isChickenReward();
    }

    public boolean isCheatBlockEnabled() {
        return this.getStorage().getFeatures().isCheatBlock();
    }

    public boolean isDeathMessagesEnabled() {
        return this.getStorage().getFeatures().isDeathMessages();
    }
    // endregion

    // region Restart
    /** {@code restart.mode}; unknown values mean {@code stop} (logged). */
    public RestartMode getRestartMode() {
        String mode = this.getStorage().getRestart().getMode();
        if (mode == null) return RestartMode.STOP;
        return RestartMode.parse(mode).orElseGet(() -> {
            if (this.warned.add(RESTART + "mode")) {
                this.getPluginLogger().warning("Unknown restart mode '" + mode + "' in " + FILE_NAME + ", using stop");
            }
            return RestartMode.STOP;
        });
    }

    public int getRestartCountdownSeconds() {
        return bounded(
                RESTART + "countdownSeconds",
                this.getStorage().getRestart().getCountdownSeconds(),
                Countdown.MIN_SECONDS,
                Countdown.MAX_SECONDS);
    }
    // endregion

    // region Flags
    public int getFlagMaxPerChunk() {
        return bounded("flags.maxPerChunk", this.getStorage().getFlags().getMaxPerChunk(), 1, MAX_FLAGS_PER_CHUNK);
    }

    public int getFlagMaxDisplays() {
        return bounded("flags.maxDisplays", this.getStorage().getFlags().getMaxDisplays(), 1, MAX_FLAG_DISPLAYS);
    }

    public int getFlagUpdatePeriod() {
        return bounded("flags.updatePeriod", this.getStorage().getFlags().getUpdatePeriod(), 1, MAX_FLAG_UPDATE_PERIOD);
    }

    public int getFlagMaxDesignSize() {
        return bounded(
                "flags.maxDesignSize",
                this.getStorage().getFlags().getMaxDesignSize(),
                MIN_DESIGN_SIZE,
                MAX_DESIGN_SIZE);
    }

    public double getFlagMaxLength() {
        return bounded(
                "flags.maxLength", this.getStorage().getFlags().getMaxLength(), MIN_FLAG_LENGTH, MAX_FLAG_LENGTH);
    }

    public double getFlagMaxHeight() {
        return bounded(
                "flags.maxHeight", this.getStorage().getFlags().getMaxHeight(), MIN_FLAG_HEIGHT, MAX_FLAG_HEIGHT);
    }
    // endregion

    // region Vehicle
    public double getVehicleMaxSpeedKmh() {
        return speed("vehicle.maxSpeedKmh", this.getStorage().getVehicle().getMaxSpeedKmh());
    }

    public double getVehicleMaxReverseSpeedKmh() {
        return speed(
                "vehicle.maxReverseSpeedKmh", this.getStorage().getVehicle().getMaxReverseSpeedKmh());
    }

    public double getVehicleMaxWaterSpeedKmh() {
        return speed("vehicle.maxWaterSpeedKmh", this.getStorage().getVehicle().getMaxWaterSpeedKmh());
    }

    double speed(String key, double kmh) {
        return bounded(key, kmh, MIN_SPEED_KMH, MAX_SPEED_KMH);
    }

    /** The horn of one kind; broken parts are replaced by the default horn (logged once). */
    public HornTune getHorn(HornKind kind) {
        PluginObject.Horns horns = this.getStorage().getVehicle().getHorns();
        PluginObject.Horns defaults = new PluginObject.Horns();
        PluginObject.Horn fallback = horn(defaults, kind);
        PluginObject.Horn horn = horns == null ? null : horn(horns, kind);
        return tune(horn == null ? fallback : horn, HORNS + kind.id(), fallback);
    }

    /** The entry of one kind in the {@code horns} section (may be null). */
    static PluginObject.@Nullable Horn horn(PluginObject.Horns horns, HornKind kind) {
        return switch (kind) {
            case CLASSIC -> horns.getClassic();
            case MELODY -> horns.getMelody();
            case SIREN -> horns.getSiren();
            case TRUCK -> horns.getTruck();
            case BELL -> horns.getBell();
            case BOAT -> horns.getBoat();
        };
    }

    HornTune tune(PluginObject.Horn horn, String key, PluginObject.Horn fallback) {
        String sound = horn.getSound();
        if (sound == null || !SOUND_KEY.matcher(sound).matches()) {
            warnOnce(key + ".sound", sound, "is no sound key, using " + fallback.getSound());
            sound = fallback.getSound();
        }
        float volume = (float) bounded(key + ".volume", horn.getVolume(), MIN_HORN_VOLUME, MAX_HORN_VOLUME);
        List<PluginObject.Note> notes = horn.getNotes() == null
                ? List.of()
                : horn.getNotes().stream().filter(Objects::nonNull).toList();
        if (notes.isEmpty() || notes.size() > MAX_HORN_NOTES) {
            warnOnce(key + ".notes", notes.size(), "needs 1 to " + MAX_HORN_NOTES + " notes, using the default");
            notes = fallback.getNotes();
        }
        List<HornTune.Note> tuned = new ArrayList<>();
        int length = 0;
        for (PluginObject.Note note : notes) {
            int pitch = bounded(key + ".notes.note", note.getNote(), HornTune.MIN_NOTE, HornTune.MAX_NOTE);
            int ticks = bounded(key + ".notes.ticks", note.getTicks(), 0, MAX_NOTE_TICKS);
            if (length + ticks > MAX_HORN_TICKS) {
                warnOnce(key + ".notes", length + ticks, "is longer than " + MAX_HORN_TICKS + " ticks, cut off");
                break;
            }
            length += ticks;
            tuned.add(new HornTune.Note(pitch, ticks));
        }
        return new HornTune(sound, volume, tuned);
    }
    // endregion

    // region Others
    public int getMaxHomes() {
        return bounded("homes.maxHomes", this.getStorage().getHomes().getMaxHomes(), 1, MAX_HOMES);
    }

    public int getAfkTimeoutSeconds() {
        return bounded(
                "afk.timeoutSeconds", this.getStorage().getAfk().getTimeoutSeconds(), MIN_AFK_SECONDS, MAX_AFK_SECONDS);
    }

    public int getChatImageCooldownSeconds() {
        return bounded(
                "chatImage.cooldownSeconds",
                this.getStorage().getChatImage().getCooldownSeconds(),
                0,
                MAX_COOLDOWN_SECONDS);
    }

    public int getChatImageMaxWidth() {
        return bounded("chatImage.maxWidth", this.getStorage().getChatImage().getMaxWidth(), 1, MAX_IMAGE_WIDTH);
    }

    public int getChatImageMaxHeight() {
        return bounded("chatImage.maxHeight", this.getStorage().getChatImage().getMaxHeight(), 1, MAX_IMAGE_HEIGHT);
    }

    public int getSignRange() {
        return bounded(SIGN + "range", this.getStorage().getSign().getRange(), 1, MAX_SIGN_RANGE);
    }

    public int getDropChestRange() {
        return bounded("dropChest.range", this.getStorage().getDropChest().getRange(), 1, MAX_DROP_CHEST_RANGE);
    }

    public int getStatsTopLimit() {
        return bounded("stats.topLimit", this.getStorage().getStats().getTopLimit(), 1, MAX_TOP_LIMIT);
    }

    public int getTpaTimeoutSeconds() {
        return bounded(
                "teleport.tpaTimeoutSeconds",
                this.getStorage().getTeleport().getTpaTimeoutSeconds(),
                MIN_TPA_TIMEOUT_SECONDS,
                MAX_TPA_TIMEOUT_SECONDS);
    }

    public int getTpaCooldownSeconds() {
        return bounded(
                "teleport.tpaCooldownSeconds",
                this.getStorage().getTeleport().getTpaCooldownSeconds(),
                0,
                MAX_TPA_COOLDOWN_SECONDS);
    }

    public int getTpaWarmupSeconds() {
        return bounded(
                "teleport.tpaWarmupSeconds",
                this.getStorage().getTeleport().getTpaWarmupSeconds(),
                0,
                MAX_TPA_WARMUP_SECONDS);
    }

    public int getSpawnWarmupSeconds() {
        return bounded(
                "teleport.spawnWarmupSeconds",
                this.getStorage().getTeleport().getSpawnWarmupSeconds(),
                0,
                MAX_TPA_WARMUP_SECONDS);
    }

    public boolean isVanishItemPickup() {
        return this.getStorage().getVanish().isItemPickup();
    }

    public boolean isVanishSilentContainers() {
        return this.getStorage().getVanish().isSilentContainers();
    }

    public boolean isVanishGlow() {
        return this.getStorage().getVanish().isGlow();
    }
    // endregion

    // region Limits
    /** {@code value} clamped to {@code min..max}; a value outside is logged once per key. */
    protected int bounded(String key, int value, int min, int max) {
        int clamped = Math.clamp(value, min, max);
        if (clamped != value) warn(key, value, clamped, min, max);
        return clamped;
    }

    /** {@code value} clamped to {@code min..max}; NaN gives {@code min}. A value outside is logged once per key. */
    protected double bounded(String key, double value, double min, double max) {
        double clamped = Double.isNaN(value) ? min : Math.clamp(value, min, max);
        if (clamped != value) warn(key, value, clamped, min, max);
        return clamped;
    }

    void warnOnce(String key, Object value, String problem) {
        if (!this.warned.add(key)) return;
        this.getPluginLogger().warning(FILE_NAME + ": " + key + " = " + value + " " + problem);
    }

    void warn(String key, Object value, Object clamped, Object min, Object max) {
        if (!this.warned.add(key)) return;
        this.getPluginLogger()
                .warning(FILE_NAME + ": " + key + " = " + value + " is outside " + min + ".." + max + ", using "
                        + clamped);
    }
    // endregion
}
