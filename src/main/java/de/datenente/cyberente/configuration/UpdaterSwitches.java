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

/** Sets one switch of an entry of {@code updater.json}; true if it changed. */
final class UpdaterSwitches {

    private UpdaterSwitches() {}

    static boolean set(UpdaterObject.PluginOptions options, UpdaterConfig.Setting setting, boolean on) {
        // Missing values: true (fillDefaults writes them on start)
        return switch (setting) {
            case NOTIFY -> {
                boolean before = !Boolean.FALSE.equals(options.getNotify());
                options.setNotify(on);
                yield before != on;
            }
            case MAJOR_UPDATES -> {
                boolean before = !Boolean.FALSE.equals(options.getMajorUpdates());
                options.setMajorUpdates(on);
                yield before != on;
            }
            case AUTO_UPDATE -> {
                boolean before = !Boolean.FALSE.equals(options.getAutoUpdate());
                options.setAutoUpdate(on);
                yield before != on;
            }
        };
    }

    static boolean set(UpdaterObject.ResourcePackOptions pack, UpdaterConfig.Setting setting, boolean on) {
        return switch (setting) {
            case NOTIFY -> {
                boolean before = pack.isNotify();
                pack.setNotify(on);
                yield before != on;
            }
            case MAJOR_UPDATES -> {
                boolean before = pack.isMajorUpdates();
                pack.setMajorUpdates(on);
                yield before != on;
            }
            case AUTO_UPDATE -> {
                if (pack.getJava() == null) pack.setJava(new UpdaterObject.JavaOptions());
                if (pack.getBedrock() == null) pack.setBedrock(new UpdaterObject.BedrockOptions());
                boolean before =
                        pack.getJava().isAutoUpdate() && pack.getBedrock().isAutoUpdate();
                boolean beforeAny =
                        pack.getJava().isAutoUpdate() || pack.getBedrock().isAutoUpdate();
                pack.getJava().setAutoUpdate(on);
                pack.getBedrock().setAutoUpdate(on);
                yield on ? !before : beforeAny;
            }
        };
    }
}
