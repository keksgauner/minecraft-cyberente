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
package de.datenente.cyberente.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.UpdaterModule;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.Test;

class UpdateSubcommandTest {

    static CommandSender sender(boolean manage) {
        CommandSender sender = mock(CommandSender.class);
        when(sender.hasPermission(Updater.PERMISSION)).thenReturn(true);
        when(sender.hasPermission(UpdaterModule.MANAGE_PERMISSION)).thenReturn(manage);
        return sender;
    }

    static UpdaterModule module() {
        UpdaterModule module = mock(UpdaterModule.class);
        Updater updater = mock(Updater.class);
        when(module.updater()).thenReturn(updater);
        when(module.entryKeys()).thenReturn(List.of("viaversion", "resourcepack"));
        return module;
    }

    @Test
    void switchesAreParsed() {
        UpdaterModule module = module();
        UpdateSubcommand command = new UpdateSubcommand(module, mock(Messages.class));
        CommandSender admin = sender(true);

        command.execute(admin, new String[] {"update", "enable"});
        verify(module).setEnabled(admin, true);
        command.execute(admin, new String[] {"update", "notify", "ViaVersion", "off"});
        verify(module).setEntry(admin, "ViaVersion", UpdaterConfig.Setting.NOTIFY, false);
        command.execute(admin, new String[] {"update", "majorupdates", "all", "off"});
        verify(module).setEntry(admin, "all", UpdaterConfig.Setting.MAJOR_UPDATES, false);
        command.execute(admin, new String[] {"update", "autoupdate", "all", "on"});
        verify(module).setEntry(admin, "all", UpdaterConfig.Setting.AUTO_UPDATE, true);
        command.execute(admin, new String[] {"update", "prereleases", "resourcepack", "none"});
        verify(module).setPreReleases(admin, "resourcepack", PreReleases.NONE);
        command.execute(admin, new String[] {"update", "prereleases", "all", "beta,RC", "snapshot"});
        verify(module)
                .setPreReleases(
                        admin,
                        "all",
                        PreReleases.of(PreReleases.Kind.BETA, PreReleases.Kind.RC, PreReleases.Kind.SNAPSHOT));
        command.execute(admin, new String[] {"update", "autorestart", "empty", "on"});
        verify(module).setAutoRestart(admin, UpdaterConfig.RestartSwitch.EMPTY_SERVER, true);
        command.execute(admin, new String[] {"update", "autorestart", "Countdown", "off"});
        verify(module).setAutoRestart(admin, UpdaterConfig.RestartSwitch.COUNTDOWN, false);
    }

    @Test
    void brokenOrForbiddenChangesDoNothing() {
        UpdaterModule module = module();
        UpdateSubcommand command = new UpdateSubcommand(module, mock(Messages.class));
        CommandSender admin = sender(true);
        command.execute(admin, new String[] {"update", "disable", "viaversion"});
        command.execute(admin, new String[] {"update", "notify", "viaversion"});
        command.execute(admin, new String[] {"update", "autoupdate", "viaversion", "maybe"});
        command.execute(admin, new String[] {"update", "autorestart"});
        command.execute(admin, new String[] {"update", "autorestart", "on"});
        command.execute(admin, new String[] {"update", "autorestart", "later", "on"});
        command.execute(admin, new String[] {"update", "prereleases", "viaversion"});
        command.execute(admin, new String[] {"update", "prereleases", "viaversion", "nightly"});
        CommandSender op = sender(false);
        command.execute(op, new String[] {"update", "enable"});
        command.execute(op, new String[] {"update", "autoupdate", "viaversion", "on"});
        verify(module, never()).setEnabled(any(), anyBoolean());
        verify(module, never()).setEntry(any(), anyString(), any(), anyBoolean());
        verify(module, never()).setAutoRestart(any(), any(), anyBoolean());
        verify(module, never()).setPreReleases(any(), anyString(), any());
    }

    @Test
    void onOff() {
        assertEquals(Optional.of(true), UpdateSubcommand.onOff("On"));
        assertEquals(Optional.of(false), UpdateSubcommand.onOff("off"));
        assertEquals(Optional.empty(), UpdateSubcommand.onOff("an"));
    }
}
