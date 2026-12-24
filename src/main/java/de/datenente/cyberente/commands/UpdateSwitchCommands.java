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

import static de.datenente.cyberente.commands.UpdateSubcommand.AUTO_RESTART;
import static de.datenente.cyberente.commands.UpdateSubcommand.AUTO_UPDATE;
import static de.datenente.cyberente.commands.UpdateSubcommand.COUNTDOWN;
import static de.datenente.cyberente.commands.UpdateSubcommand.DISABLE;
import static de.datenente.cyberente.commands.UpdateSubcommand.EMPTY;
import static de.datenente.cyberente.commands.UpdateSubcommand.ENABLE;
import static de.datenente.cyberente.commands.UpdateSubcommand.INSTALL_MISSING;
import static de.datenente.cyberente.commands.UpdateSubcommand.NOTIFY;
import static de.datenente.cyberente.commands.UpdateSubcommand.OFF;
import static de.datenente.cyberente.commands.UpdateSubcommand.ON;
import static de.datenente.cyberente.commands.UpdateSubcommand.PRE_RELEASES;
import static de.datenente.cyberente.commands.UpdateSubcommand.SERVER;

import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.UpdaterModule;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import org.bukkit.command.CommandSender;

/** The switches of {@code /cyberente update}: changes in {@code updater.json}, see {@link UpdateSubcommand}. */
final class UpdateSwitchCommands {

    final UpdaterModule updater;
    final Messages messages;

    /** Shows the help after a wrong or incomplete subcommand. */
    final Consumer<CommandSender> usage;

    UpdateSwitchCommands(UpdaterModule updater, Messages messages, Consumer<CommandSender> usage) {
        this.updater = updater;
        this.messages = messages;
        this.usage = usage;
    }

    /** The switches; needs {@link UpdaterModule#MANAGE_PERMISSION}. */
    void execute(CommandSender sender, String action, List<String> words) {
        if (!sender.hasPermission(UpdaterModule.MANAGE_PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        boolean enable = ENABLE.equals(action);
        switch (action) {
            case ENABLE, DISABLE -> {
                if (words.size() == 1) {
                    this.updater.setEnabled(sender, enable);
                } else {
                    this.usage.accept(sender);
                }
            }
            case AUTO_RESTART -> setAutoRestart(sender, words);
            case PRE_RELEASES -> setPreReleases(sender, words);
            default -> setEntry(sender, action, words);
        }
    }

    void setAutoRestart(CommandSender sender, List<String> words) {
        Optional<UpdaterConfig.RestartSwitch> which =
                words.size() == 3 ? restartSwitch(words.get(1)) : Optional.empty();
        Optional<Boolean> on = words.size() == 3 ? onOff(words.get(2)) : Optional.empty();
        if (which.isPresent() && on.isPresent()) {
            this.updater.setAutoRestart(sender, which.get(), on.get());
        } else {
            this.usage.accept(sender);
        }
    }

    void setPreReleases(CommandSender sender, List<String> words) {
        if (words.size() < 3) {
            this.usage.accept(sender);
            return;
        }
        String entry = words.get(1);
        String kinds = String.join(",", words.subList(2, words.size()));
        try {
            if (SERVER.equalsIgnoreCase(entry)) {
                this.updater.setServerPreReleases(sender, preReleases(kinds));
                return;
            }
            this.updater.setPreReleases(sender, entry, preReleases(kinds));
        } catch (IllegalArgumentException ex) {
            this.messages.send(sender, "updater.manage.pre-releases-unknown", kinds);
        }
    }

    /** The on/off switches of one entry. */
    void setEntry(CommandSender sender, String action, List<String> words) {
        Optional<Boolean> on = words.size() == 3 ? onOff(words.get(2)) : Optional.empty();
        if (on.isEmpty()) {
            this.usage.accept(sender);
            return;
        }
        String entry = words.get(1);
        if (INSTALL_MISSING.equals(action)) {
            this.updater.setInstallMissing(sender, entry, on.get());
            return;
        }
        UpdaterConfig.Setting setting = switch (action) {
            case NOTIFY -> UpdaterConfig.Setting.NOTIFY;
            case AUTO_UPDATE -> UpdaterConfig.Setting.AUTO_UPDATE;
            default -> UpdaterConfig.Setting.MAJOR_UPDATES;
        };
        this.updater.setEntry(sender, entry, setting, on.get());
    }

    /** {@code empty}/{@code countdown}; empty for anything else. */
    static Optional<UpdaterConfig.RestartSwitch> restartSwitch(String word) {
        String typed = word.toLowerCase(Locale.ROOT);
        if (EMPTY.equals(typed)) return Optional.of(UpdaterConfig.RestartSwitch.EMPTY_SERVER);
        if (COUNTDOWN.equals(typed)) return Optional.of(UpdaterConfig.RestartSwitch.COUNTDOWN);
        return Optional.empty();
    }

    /**
     * {@code none} or kinds separated by commas or spaces, e.g. {@code beta,rc}.
     *
     * @throws IllegalArgumentException for an unknown kind
     */
    static PreReleases preReleases(String typed) {
        List<String> kinds = new ArrayList<>();
        for (String word : typed.split("[,\\s]+")) {
            if (!word.isBlank()) kinds.add(word);
        }
        if (kinds.size() == 1 && PreReleases.NONE_WORD.equalsIgnoreCase(kinds.getFirst())) return PreReleases.NONE;
        return PreReleases.of(kinds);
    }

    /** {@code on}/{@code off}; empty for anything else. */
    static Optional<Boolean> onOff(String word) {
        String typed = word.toLowerCase(Locale.ROOT);
        if (ON.equals(typed)) return Optional.of(true);
        if (OFF.equals(typed)) return Optional.of(false);
        return Optional.empty();
    }
}
