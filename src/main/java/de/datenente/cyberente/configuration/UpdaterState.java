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

import de.datenente.cyberente.configuration.mappings.UpdaterStateObject;
import de.datenente.cyberente.updater.Checksum;
import de.datenente.cyberente.updater.HashAlgorithm;
import de.datenente.cyberente.updater.LastCheckStore;
import de.datenente.cyberente.updater.pack.ActivePack;
import de.datenente.cyberente.updater.pack.ActivePackStore;
import de.datenente.cyberente.utils.configuration.JsonDocument;
import de.datenente.cyberente.utils.configuration.RenamedFile;
import java.net.URI;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * {@code plugins/CyberEnte/updater-lock.json} (until ADR-030 {@code updater-state.json}, renamed on start): what the
 * updater activated, so it survives a restart without asking GitHub (the Java pack sent on join), and the time of
 * the last check. Read on the main thread, written by async installs.
 */
public class UpdaterState extends JsonDocument<UpdaterStateObject> implements ActivePackStore, LastCheckStore {

    public static final String FILE_NAME = "updater-lock.json";

    /** The name up to 3.2.0. */
    public static final String OLD_FILE_NAME = "updater-state.json";

    static final String HTTPS = "https";

    public UpdaterState(Logger pluginLogger, Path dataDirectory) {
        super(
                pluginLogger,
                RenamedFile.rename(pluginLogger, dataDirectory, OLD_FILE_NAME, FILE_NAME),
                UpdaterStateObject.class,
                FILE_NAME);
    }

    @Override
    public void loadContent() {
        // Nothing to complete: the file only holds what the plugin wrote
    }

    @Override
    public synchronized Optional<ActivePack> activePack() {
        UpdaterStateObject.ActivePackObject pack = this.getStorage().getResourcePack();
        if (pack == null || pack.getUrl() == null || pack.getVersion() == null) return Optional.empty();
        Optional<Checksum> sha1 = Checksum.of(HashAlgorithm.SHA1, pack.getSha1());
        URI url;
        try {
            url = URI.create(pack.getUrl());
        } catch (IllegalArgumentException ex) {
            // Edited by hand: no pack instead of a broken one
            return Optional.empty();
        }
        if (sha1.isEmpty()
                || url.getScheme() == null
                || !HTTPS.equals(url.getScheme().toLowerCase(Locale.ROOT))) {
            return Optional.empty();
        }
        return Optional.of(new ActivePack(url, sha1.get().hex(), pack.getVersion()));
    }

    @Override
    public synchronized Optional<Instant> lastCheck() {
        String text = this.getStorage().getLastCheck();
        if (text == null) return Optional.empty();
        try {
            return Optional.of(Instant.parse(text));
        } catch (DateTimeParseException ex) {
            // Edited by hand: check again
            return Optional.empty();
        }
    }

    @Override
    public synchronized void checked(Instant time) {
        this.getStorage().setLastCheck(time.toString());
        this.save();
    }

    @Override
    public synchronized void activate(ActivePack pack) {
        UpdaterStateObject.ActivePackObject object = new UpdaterStateObject.ActivePackObject();
        object.setUrl(pack.url().toString());
        object.setSha1(pack.sha1());
        object.setVersion(pack.version());
        this.getStorage().setResourcePack(object);
        this.save();
    }
}
