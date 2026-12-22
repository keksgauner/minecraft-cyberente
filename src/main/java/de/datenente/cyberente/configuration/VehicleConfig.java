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
import com.google.gson.JsonParseException;
import de.datenente.cyberente.configuration.mappings.VehicleObject;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import de.datenente.cyberente.vehicles.CarModel;
import de.datenente.cyberente.vehicles.HornKind;
import de.datenente.cyberente.vehicles.HornTune;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * {@code plugins/CyberEnte/vehicle.json}: top speeds and horns of the car. Read on start; values outside their range
 * are clamped (logged once), the file keeps what was written. Up to 3.9.0 this was the {@code vehicle} section of
 * {@code config.json}: a file without {@code configVersion} takes it from there once ({@link #migrateFromConfig}).
 * Must be created before {@link PluginConfig}, which drops the old section when it saves.
 */
public class VehicleConfig extends BoundedConfig<VehicleObject> {

    public static final String FILE_NAME = "vehicle.json";

    /**
     * Layout of the file. 1: first version (3.9.1). 2: pack sounds named cyberente:vehicle/horn.* (3.9.2). 3: longer
     * melody (3.9.3). 4: top speed per car model, classic takes the old maxSpeedKmh (3.9.5).
     */
    public static final int CONFIG_VERSION = 4;

    /** The section in {@link PluginConfig#FILE_NAME} up to 3.9.0. */
    static final String OLD_SECTION = "vehicle";

    // region Ranges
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
    // endregion

    /** Section prefix for log keys: a dotted lower-case literal would count as a message key (MessagesTest). */
    static final String HORNS = "horns.";

    /** Section prefix for log keys of the model speeds, see {@link #HORNS}. */
    static final String MODEL_SPEEDS = "modelMaxSpeedKmh.";

    /** Section prefix for log keys of the speeds in space worlds, see {@link #HORNS}. */
    static final String SPACE_SPEEDS = "modelSpaceSpeedKmh.";

    public VehicleConfig(Logger pluginLogger, Path dataDirectory) {
        super(pluginLogger, dataDirectory, VehicleObject.class, FILE_NAME);
    }

    @Override
    public void loadContent() {
        if (this.getStorage() == null) return;
        if (this.getStorage().getConfigVersion() < 1) migrateFromConfig();
        fillDefaults(this.getStorage());
        if (this.getStorage().getConfigVersion() < 2) renamePackSounds(this.getStorage());
        if (this.getStorage().getConfigVersion() < 3) lengthenMelody(this.getStorage());
        if (this.getStorage().getConfigVersion() < 4) keepClassicSpeed(this.getStorage());
        this.getStorage()
                .setConfigVersion(Math.max(CONFIG_VERSION, this.getStorage().getConfigVersion()));
        // Save once so keys added in newer versions show up in the file
        this.save();
    }

    // region Migration
    /** Takes the {@code vehicle} section of {@code config.json} (3.8.0 to 3.9.0), if there is one. */
    void migrateFromConfig() {
        Optional<JsonObject> config =
                JsonFiles.file(this.getDataDirectory().resolve(PluginConfig.FILE_NAME), this.getPluginLogger());
        if (config.isEmpty()) return;
        JsonElement section = config.get().get(OLD_SECTION);
        if (section == null || !section.isJsonObject()) return;
        try {
            VehicleObject old = this.getGson().fromJson(section, VehicleObject.class);
            if (old == null) return;
            // Layout of 3.9.1: the later migrations only touch untouched defaults, so they may run
            old.setConfigVersion(1);
            this.storage = old;
            this.getPluginLogger()
                    .info("Moved the " + OLD_SECTION + " section from " + PluginConfig.FILE_NAME + " to " + FILE_NAME);
        } catch (JsonParseException ex) {
            this.getPluginLogger()
                    .warning("Ignoring the broken " + OLD_SECTION + " section in " + PluginConfig.FILE_NAME);
        }
    }

    /** The default pack sounds of 3.9.1 ({@code cyberente:horn.*}) get the new names; own sounds stay. */
    static void renamePackSounds(VehicleObject config) {
        for (HornKind kind : HornKind.values()) {
            VehicleObject.Horn horn = horn(config.getHorns(), kind);
            if (horn != null && (VehicleObject.Horns.OLD_PACK_SOUND_PREFIX + kind.id()).equals(horn.getPackSound())) {
                horn.setPackSound(VehicleObject.Horns.pack(kind.id()));
            }
        }
    }

    /** The old default melody gets the longer one (matches the pack sound); an own melody stays. */
    static void lengthenMelody(VehicleObject config) {
        VehicleObject.Horn melody = config.getHorns().getMelody();
        if (melody == null || melody.getNotes() == null) return;
        int[][] old = VehicleObject.Horns.OLD_MELODY;
        List<VehicleObject.Note> notes = melody.getNotes();
        if (notes.size() != old.length) return;
        for (int i = 0; i < old.length; i++) {
            VehicleObject.Note note = notes.get(i);
            if (note == null || note.getNote() != old[i][0] || note.getTicks() != old[i][1]) return;
        }
        melody.setNotes(new VehicleObject.Horns().getMelody().getNotes());
    }

    /** The classic car keeps the top speed of before (maxSpeedKmh, maybe changed by the admin). */
    static void keepClassicSpeed(VehicleObject config) {
        config.getModelMaxSpeedKmh().put(CarModel.DEFAULT_ID, config.getMaxSpeedKmh());
    }

    /** Sections set to {@code null} in the file get their defaults. */
    static void fillDefaults(VehicleObject config) {
        config.setModelMaxSpeedKmh(withDefaults(config.getModelMaxSpeedKmh(), VehicleObject.defaultModelSpeeds()));
        config.setModelSpaceSpeedKmh(withDefaults(config.getModelSpaceSpeedKmh(), VehicleObject.defaultSpaceSpeeds()));
        if (config.getHorns() == null) config.setHorns(new VehicleObject.Horns());
        VehicleObject.Horns horns = config.getHorns();
        VehicleObject.Horns defaultHorns = new VehicleObject.Horns();
        if (horns.getClassic() == null) horns.setClassic(defaultHorns.getClassic());
        if (horns.getMelody() == null) horns.setMelody(defaultHorns.getMelody());
        if (horns.getSiren() == null) horns.setSiren(defaultHorns.getSiren());
        if (horns.getTruck() == null) horns.setTruck(defaultHorns.getTruck());
        if (horns.getBell() == null) horns.setBell(defaultHorns.getBell());
        if (horns.getBoat() == null) horns.setBoat(defaultHorns.getBoat());
        // Files from before the pack sounds: null = not written yet, "" = switched off on purpose
        for (HornKind kind : HornKind.values()) {
            VehicleObject.Horn horn = horn(horns, kind);
            VehicleObject.Horn defaultHorn = horn(defaultHorns, kind);
            if (horn != null && defaultHorn != null && horn.getPackSound() == null) {
                horn.setPackSound(defaultHorn.getPackSound());
            }
        }
    }

    /** The speeds of the file (may be null), missing models taken from the defaults. */
    static Map<String, Double> withDefaults(@Nullable Map<String, Double> written, Map<String, Double> defaults) {
        Map<String, Double> speeds = new LinkedHashMap<>(defaults);
        if (written == null) return speeds;
        written.forEach((model, kmh) -> {
            if (kmh != null) speeds.put(model, kmh);
        });
        return speeds;
    }
    // endregion

    // region Speeds
    public double getMaxSpeedKmh() {
        return speed("maxSpeedKmh", this.getStorage().getMaxSpeedKmh());
    }

    public double getMaxReverseSpeedKmh() {
        return speed("maxReverseSpeedKmh", this.getStorage().getMaxReverseSpeedKmh());
    }

    public double getMaxWaterSpeedKmh() {
        return speed("maxWaterSpeedKmh", this.getStorage().getMaxWaterSpeedKmh());
    }

    /** Top speed per car model (km/h, bounded like maxSpeedKmh). */
    public Map<String, Double> getModelMaxSpeedsKmh() {
        return speeds(MODEL_SPEEDS, this.getStorage().getModelMaxSpeedKmh());
    }

    /** Top speed per car model in space worlds (km/h, same bounds); only models that differ there. */
    public Map<String, Double> getModelSpaceSpeedsKmh() {
        return speeds(SPACE_SPEEDS, this.getStorage().getModelSpaceSpeedKmh());
    }

    Map<String, Double> speeds(String keyPrefix, Map<String, Double> written) {
        Map<String, Double> speeds = new LinkedHashMap<>();
        written.forEach((model, kmh) -> speeds.put(model, speed(keyPrefix + model, kmh)));
        return speeds;
    }

    double speed(String key, double kmh) {
        return bounded(key, kmh, MIN_SPEED_KMH, MAX_SPEED_KMH);
    }
    // endregion

    // region Horns
    /** The horn of one kind; broken parts are replaced by the default horn (logged once). */
    public HornTune getHorn(HornKind kind) {
        VehicleObject.Horns horns = this.getStorage().getHorns();
        VehicleObject.Horn fallback = horn(new VehicleObject.Horns(), kind);
        VehicleObject.Horn horn = horns == null ? null : horn(horns, kind);
        return tune(horn == null ? fallback : horn, HORNS + kind.id(), fallback);
    }

    /** The entry of one kind in the {@code horns} section (may be null). */
    static VehicleObject.@Nullable Horn horn(VehicleObject.Horns horns, HornKind kind) {
        return switch (kind) {
            case CLASSIC -> horns.getClassic();
            case MELODY -> horns.getMelody();
            case SIREN -> horns.getSiren();
            case TRUCK -> horns.getTruck();
            case BELL -> horns.getBell();
            case BOAT -> horns.getBoat();
        };
    }

    /** The resource pack sound of a horn, or "" (none, or not a sound key: logged once). */
    String packSound(VehicleObject.Horn horn, String key) {
        String packSound = horn.getPackSound();
        if (packSound == null || packSound.isEmpty()) return "";
        if (!SOUND_KEY.matcher(packSound).matches()) {
            warnOnce(key + ".packSound", packSound, "is no sound key, playing the notes only");
            return "";
        }
        return packSound;
    }

    HornTune tune(VehicleObject.Horn horn, String key, VehicleObject.Horn fallback) {
        String sound = horn.getSound();
        if (sound == null || !SOUND_KEY.matcher(sound).matches()) {
            warnOnce(key + ".sound", sound, "is no sound key, using " + fallback.getSound());
            sound = fallback.getSound();
        }
        float volume = (float) bounded(key + ".volume", horn.getVolume(), MIN_HORN_VOLUME, MAX_HORN_VOLUME);
        List<VehicleObject.Note> notes = horn.getNotes() == null
                ? List.of()
                : horn.getNotes().stream().filter(Objects::nonNull).toList();
        if (notes.isEmpty() || notes.size() > MAX_HORN_NOTES) {
            warnOnce(key + ".notes", notes.size(), "needs 1 to " + MAX_HORN_NOTES + " notes, using the default");
            notes = fallback.getNotes();
        }
        List<HornTune.Note> tuned = new ArrayList<>();
        int length = 0;
        for (VehicleObject.Note note : notes) {
            int pitch = bounded(key + ".notes.note", note.getNote(), HornTune.MIN_NOTE, HornTune.MAX_NOTE);
            int ticks = bounded(key + ".notes.ticks", note.getTicks(), 0, MAX_NOTE_TICKS);
            if (length + ticks > MAX_HORN_TICKS) {
                warnOnce(key + ".notes", length + ticks, "is longer than " + MAX_HORN_TICKS + " ticks, cut off");
                break;
            }
            length += ticks;
            tuned.add(new HornTune.Note(pitch, ticks));
        }
        return new HornTune(sound, volume, tuned, packSound(horn, key));
    }
    // endregion
}
