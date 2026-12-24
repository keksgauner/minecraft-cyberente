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
import static de.datenente.cyberente.commands.UpdateSubcommand.CHECK;
import static de.datenente.cyberente.commands.UpdateSubcommand.COUNTDOWN;
import static de.datenente.cyberente.commands.UpdateSubcommand.DISABLE;
import static de.datenente.cyberente.commands.UpdateSubcommand.EMPTY;
import static de.datenente.cyberente.commands.UpdateSubcommand.ENABLE;
import static de.datenente.cyberente.commands.UpdateSubcommand.HELP;
import static de.datenente.cyberente.commands.UpdateSubcommand.INFO;
import static de.datenente.cyberente.commands.UpdateSubcommand.INSTALL;
import static de.datenente.cyberente.commands.UpdateSubcommand.INSTALL_MISSING;
import static de.datenente.cyberente.commands.UpdateSubcommand.LIST;
import static de.datenente.cyberente.commands.UpdateSubcommand.MAJOR_UPDATES;
import static de.datenente.cyberente.commands.UpdateSubcommand.NAME;
import static de.datenente.cyberente.commands.UpdateSubcommand.NOTIFY;
import static de.datenente.cyberente.commands.UpdateSubcommand.OFF;
import static de.datenente.cyberente.commands.UpdateSubcommand.ON;
import static de.datenente.cyberente.commands.UpdateSubcommand.PRE_RELEASES;
import static de.datenente.cyberente.commands.UpdateSubcommand.SERVER;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.configuration.UpdaterConfig;
import de.datenente.cyberente.updater.PreReleases;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.updater.server.ServerCommands;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.ArrayList;
import java.util.List;

/** The command tree of {@code /cyberente update}, with the values it suggests. */
final class UpdateNodes {

    /** Highest page number the tab completion accepts for {@code list}; a page beyond the last shows the last. */
    static final int MAX_PAGE = 100;

    /** Suggested values of {@code prereleases}; other lists like {@code beta,rc} work as well. */
    static final List<String> PRE_RELEASE_CHOICES = List.of(
            PreReleases.NONE_WORD, "alpha", "beta", "rc", "snapshot", "any", String.join(",", PreReleases.ALL_KNOWN));

    final UpdaterModule updater;

    UpdateNodes(UpdaterModule updater) {
        this.updater = updater;
    }

    LiteralArgumentBuilder<CommandSourceStack> node(Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> update = nodes.literal(NAME, Updater.PERMISSION);
        update.then(nodes.literal(HELP));
        update.then(nodes.literal(CHECK));
        update.then(nodes.literal(LIST).then(nodes.integer("page", 1, MAX_PAGE)));
        update.then(nodes.choices(nodes.literal(INSTALL), choices(), null));
        update.then(nodes.choices(nodes.literal(INFO), infoChoices(), null));
        update.then(serverNode(nodes));
        update.then(nodes.literal(ENABLE, UpdaterModule.MANAGE_PERMISSION));
        update.then(nodes.literal(DISABLE, UpdaterModule.MANAGE_PERMISSION));
        update.then(withOnOff(nodes, nodes.literal(NOTIFY, UpdaterModule.MANAGE_PERMISSION), choices()));
        update.then(withOnOff(nodes, nodes.literal(MAJOR_UPDATES, UpdaterModule.MANAGE_PERMISSION), choices()));
        update.then(withOnOff(nodes, nodes.literal(AUTO_UPDATE, UpdaterModule.MANAGE_PERMISSION), choices()));
        update.then(withOnOff(
                nodes, nodes.literal(INSTALL_MISSING, UpdaterModule.MANAGE_PERMISSION), installMissingChoices()));
        update.then(withPreReleases(
                nodes, nodes.literal(PRE_RELEASES, UpdaterModule.MANAGE_PERMISSION), preReleaseChoices()));
        update.then(withOnOff(
                nodes, nodes.literal(AUTO_RESTART, UpdaterModule.MANAGE_PERMISSION), List.of(EMPTY, COUNTDOWN)));
        return update;
    }

    /** {@code server check|install [<version> [confirm]]}; the versions come from the last check. */
    LiteralArgumentBuilder<CommandSourceStack> serverNode(Nodes nodes) {
        LiteralArgumentBuilder<CommandSourceStack> server = nodes.literal(SERVER, ServerCommands.PERMISSION);
        server.then(nodes.literal(CHECK));
        server.then(nodes.literal(INSTALL).then(nodes.text("version", (sender, words) -> serverVersions())));
        return server;
    }

    /**
     * Suggestions after {@code server install}: the running version (patch) and the newer ones from the last check,
     * these also with {@code confirm}.
     */
    List<String> serverVersions() {
        List<String> known = this.updater.server().versions();
        List<String> versions = new ArrayList<>();
        for (int index = 0; index < known.size(); index++) {
            String version = known.get(index);
            versions.add(version);
            // The first one is the running version: no confirmation needed
            if (index > 0) versions.add(version + " " + ServerCommands.CONFIRM);
        }
        return versions;
    }

    /** Targets for {@code install}: every entry and {@code all} (the targets change with the switches). */
    List<String> choices() {
        List<String> choices = new ArrayList<>(this.updater.entryKeys());
        choices.add(Updater.ALL);
        return choices;
    }

    /** Values for {@code installmissing}: the entries of {@code plugins} and {@code all}. */
    List<String> installMissingChoices() {
        List<String> choices = new ArrayList<>(this.updater.installMissingKeys());
        choices.add(UpdaterConfig.ALL);
        return choices;
    }

    /** Values for {@code info}: every entry and {@code server}. */
    List<String> infoChoices() {
        List<String> choices = new ArrayList<>(this.updater.entryKeys());
        if (!choices.contains(SERVER)) choices.add(SERVER);
        return choices;
    }

    /** Values for {@code prereleases}: every entry, {@code all} and {@code server}. */
    List<String> preReleaseChoices() {
        List<String> choices = choices();
        if (!choices.contains(SERVER)) choices.add(SERVER);
        return choices;
    }

    /** One literal per entry, each with the suggested kinds and free text for other lists. */
    static LiteralArgumentBuilder<CommandSourceStack> withPreReleases(
            Nodes nodes, LiteralArgumentBuilder<CommandSourceStack> parent, List<String> values) {
        for (String value : values) {
            LiteralArgumentBuilder<CommandSourceStack> entry = nodes.literal(value);
            for (String kinds : PRE_RELEASE_CHOICES) entry.then(nodes.literal(kinds));
            entry.then(nodes.rest("kinds"));
            parent.then(entry);
        }
        return parent;
    }

    /** One literal per value below {@code parent}, each with {@code on} and {@code off}. */
    static LiteralArgumentBuilder<CommandSourceStack> withOnOff(
            Nodes nodes, LiteralArgumentBuilder<CommandSourceStack> parent, List<String> values) {
        for (String value : values) {
            parent.then(nodes.literal(value).then(nodes.literal(ON)).then(nodes.literal(OFF)));
        }
        return parent;
    }
}
