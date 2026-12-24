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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.menu.HelpMenu;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.restart.ServerRestart;
import de.datenente.cyberente.updater.EntryInfo;
import de.datenente.cyberente.updater.EntryInfoView;
import de.datenente.cyberente.updater.Updater;
import de.datenente.cyberente.updater.UpdaterModule;
import de.datenente.cyberente.updater.server.ServerCommands;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /cyberente update} (permission {@code cyberente.update}). The words after {@code update}:
 *
 * <ul>
 *   <li>none: the entries with something to do from the last check, else one line ({@link Updater#status})
 *   <li>{@code help}: every update subcommand the sender may use ({@link #showHelp})
 *   <li>{@code check}: check now, install what has {@code autoUpdate} and show what is left ({@link Updater#check})
 *   <li>{@code list [page]}: every entry of the last check, in pages ({@link Updater#list})
 *   <li>{@code info <entry>}: switches, source, versions of the last check and backups of one entry
 *       ({@link UpdaterModule#info}); the switches are clickable with the manage permission
 *   <li>{@code install <target>}: install the update of one target ({@link Updater#install})
 *   <li>{@code install all}: install every update that can be installed
 * </ul>
 *
 * The server software (Paper/Folia, permission {@code cyberente.update.server}, ADR-034), only by command:
 *
 * <ul>
 *   <li>{@code server [check]}: newest build of the running Minecraft version and newer versions
 *   <li>{@code server install}: the newest build of the running version
 *   <li>{@code server install <version> [confirm]}: another Minecraft version, after a warning
 *   <li>{@code info server}: state, channel, last check and backups
 * </ul>
 *
 * Changing the switches in {@code updater.json} (permission {@code cyberente.update.manage}, saved and used at
 * once, {@link UpdaterModule}):
 *
 * <ul>
 *   <li>{@code enable|disable}: the whole updater
 *   <li>{@code notify|autoupdate|majorupdates <entry|all> on|off}: the switches of the entries
 *   <li>{@code installmissing <plugin|all> on|off}: install the plugin when it is missing (only entries of
 *       {@code plugins})
 *   <li>{@code prereleases <entry|all> <kind,...|none>}: the kinds of pre-releases of the entries
 *   <li>{@code prereleases server <kind,...|none>}: the channels of the server builds ({@code beta}, {@code alpha})
 *   <li>{@code autorestart empty|countdown on|off}
 * </ul>
 *
 * Anything else shows the help as well, headed "how to use it".
 */
final class UpdateSubcommand {

    static final String NAME = "update";
    static final String HELP = "help";
    static final String CHECK = "check";
    static final String LIST = "list";
    static final String INSTALL = "install";
    static final String INFO = "info";
    static final String ENABLE = "enable";
    static final String DISABLE = "disable";
    static final String NOTIFY = "notify";
    static final String AUTO_UPDATE = "autoupdate";
    static final String MAJOR_UPDATES = "majorupdates";
    static final String INSTALL_MISSING = "installmissing";
    static final String PRE_RELEASES = "prereleases";
    static final String AUTO_RESTART = "autorestart";
    static final String SERVER = "server";
    static final String EMPTY = "empty";
    static final String COUNTDOWN = "countdown";
    static final String ON = "on";
    static final String OFF = "off";

    /** {@code args[0]} is {@code update}; the words after it start here. */
    static final int FIRST_WORD = 1;

    final UpdaterModule updater;
    final Messages messages;
    final HelpMenu helpMenu;
    final BedrockPlayers bedrockPlayers;
    final EntryInfoView infoView;
    final UpdateSwitchCommands switches;
    final UpdateNodes nodes;

    UpdateSubcommand(UpdaterModule updater, Messages messages, HelpMenu helpMenu, BedrockPlayers bedrockPlayers) {
        this.updater = updater;
        this.messages = messages;
        this.helpMenu = helpMenu;
        this.bedrockPlayers = bedrockPlayers;
        this.infoView = new EntryInfoView(messages);
        this.switches = new UpdateSwitchCommands(updater, messages, this::showUsage);
        this.nodes = new UpdateNodes(updater);
    }

    void execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission(Updater.PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        List<String> words = List.of(args).subList(Math.min(FIRST_WORD, args.length), args.length);
        if (words.isEmpty()) {
            this.updater.updater().status(sender);
            return;
        }
        String action = words.getFirst().toLowerCase(Locale.ROOT);
        switch (action) {
            case HELP -> showHelp(sender, words.size() > 1);
            case LIST -> list(sender, words);
            case CHECK -> {
                if (words.size() == 1) {
                    this.updater.updater().check(sender);
                } else {
                    showUsage(sender);
                }
            }
            case INFO -> {
                if (words.size() == 2) {
                    String entry = words.get(1);
                    info(sender, entry);
                } else {
                    showUsage(sender);
                }
            }
            case INSTALL -> {
                if (words.size() == 2) {
                    String target = words.get(1);
                    this.updater.updater().install(sender, target);
                } else {
                    showUsage(sender);
                }
            }
            case SERVER -> server(sender, words);
            case ENABLE, DISABLE, NOTIFY, AUTO_UPDATE, PRE_RELEASES, MAJOR_UPDATES, INSTALL_MISSING, AUTO_RESTART ->
                this.switches.execute(sender, action, words);
            default -> showUsage(sender);
        }
    }

    /** {@code list [page]}; a page that is no number shows the help. */
    void list(CommandSender sender, List<String> words) {
        if (words.size() == 1) {
            this.updater.updater().list(sender, 1);
            return;
        }
        Optional<Integer> page = words.size() == 2 ? page(words.get(1)) : Optional.empty();
        if (page.isEmpty()) {
            showUsage(sender);
            return;
        }
        this.updater.updater().list(sender, page.get());
    }

    /** A page number from 1; empty for anything else. */
    static Optional<Integer> page(String word) {
        try {
            int page = Integer.parseInt(word);
            return page >= 1 ? Optional.of(page) : Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }

    /**
     * {@code server [check]}, {@code server install [<version> [confirm]]}; needs {@link ServerCommands#PERMISSION}.
     */
    void server(CommandSender sender, List<String> words) {
        if (!sender.hasPermission(ServerCommands.PERMISSION)) {
            this.messages.send(sender, "common.no-permission");
            return;
        }
        ServerCommands server = this.updater.server();
        String action = words.size() > 1 ? words.get(1).toLowerCase(Locale.ROOT) : CHECK;
        if (CHECK.equals(action) && words.size() <= 2) {
            server.check(sender);
            return;
        }
        if (!INSTALL.equals(action) || words.size() > 4) {
            showUsage(sender);
            return;
        }
        String version = words.size() > 2 ? words.get(2) : null;
        boolean confirmed = words.size() == 4;
        if (confirmed && !ServerCommands.CONFIRM.equalsIgnoreCase(words.get(3))) {
            showUsage(sender);
            return;
        }
        server.install(sender, version, confirmed);
    }

    /** {@code info <entry>}: chat lines (switches clickable with the manage permission) or a dialog on Bedrock. */
    void info(CommandSender sender, String entry) {
        if (SERVER.equalsIgnoreCase(entry) && sender.hasPermission(ServerCommands.PERMISSION)) {
            this.updater.server().info(sender, sender.hasPermission(UpdaterModule.MANAGE_PERMISSION));
            return;
        }
        this.updater.info(sender, entry, info -> {
            if (info.isEmpty()) {
                this.messages.send(
                        sender, "updater.manage.unknown-entry", entry, String.join(", ", this.updater.entryKeys()));
                return;
            }
            showInfo(sender, info.get());
        });
    }

    void showInfo(CommandSender sender, EntryInfo info) {
        boolean manage = sender.hasPermission(UpdaterModule.MANAGE_PERMISSION);
        if (sender instanceof Player player && this.bedrockPlayers.isBedrock(player)) {
            List<Component> lines = this.infoView.lines(info, EntryInfoView.Style.FORM);
            List<HelpMenu.CommandButton> buttons = manage
                    ? this.infoView.actions(info).stream()
                            .map(action -> new HelpMenu.CommandButton(action.label(), action.command()))
                            .toList()
                    : List.of();
            this.helpMenu.commandPage(player, lines.getFirst(), lines.subList(1, lines.size()), buttons);
            return;
        }
        EntryInfoView.Style style = manage ? EntryInfoView.Style.CHAT_MANAGE : EntryInfoView.Style.CHAT;
        for (Component line : this.infoView.lines(info, style)) sender.sendMessage(line);
    }

    /** A wrong or incomplete subcommand: the help, headed "how to use it". */
    void showUsage(CommandSender sender) {
        showHelp(sender, true);
    }

    /**
     * Every update subcommand the sender may use: check and install, the targets (or that the updater is off), the
     * switches with {@link UpdaterModule#MANAGE_PERMISSION} and {@code /cyberente restart} with its permission.
     *
     * @param wrong true after a wrong or incomplete subcommand
     */
    void showHelp(CommandSender sender, boolean wrong) {
        this.messages.send(sender, wrong ? "updater.help.wrong" : "updater.help.header");
        this.messages.send(sender, "updater.help.commands");
        List<String> targets = this.updater.updater().targetKeys();
        if (targets.isEmpty()) {
            this.messages.send(sender, "updater.help.no-targets");
        } else {
            this.messages.send(sender, "updater.help.targets", String.join(", ", targets));
        }
        if (sender.hasPermission(UpdaterModule.MANAGE_PERMISSION)) {
            this.messages.send(
                    sender,
                    "updater.help.manage",
                    String.join(", ", this.updater.entryKeys()),
                    String.join(", ", this.updater.installMissingKeys()));
        }
        if (sender.hasPermission(ServerCommands.PERMISSION)) this.messages.send(sender, "updater.help.server");
        if (sender.hasPermission(ServerRestart.PERMISSION)) this.messages.send(sender, "updater.help.restart");
    }

    LiteralArgumentBuilder<CommandSourceStack> node(Nodes nodes) {
        return this.nodes.node(nodes);
    }
}
