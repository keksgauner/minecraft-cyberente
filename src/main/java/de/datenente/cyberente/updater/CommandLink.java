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
package de.datenente.cyberente.updater;

/**
 * A command as a value of a {@link MessageLine}: Java players get the label, which runs the command on click (hover:
 * the command); Bedrock players have no clicks in the chat and get the command as text ({@link UpdateOutput}).
 *
 * @param command the command with the slash, e.g. {@code /cyberente update install geyser}
 * @param labelKey the message key of the clickable label, e.g. {@code updater.link.install}
 */
public record CommandLink(String command, String labelKey) {

    /** {@code /cyberente update}; the subcommands follow after a space. */
    public static final String UPDATE = "/cyberente update";

    /** {@code /cyberente update install <key>}. */
    static CommandLink install(String key) {
        return new CommandLink(UPDATE + " install " + key, "updater.link.install");
    }

    /** {@code /cyberente update install all}. */
    static CommandLink installAll() {
        return new CommandLink(UPDATE + " install " + Updater.ALL, "updater.link.install-all");
    }

    /** {@code /cyberente update list [page]}. */
    static CommandLink list(int page, String labelKey) {
        return new CommandLink(UPDATE + " list " + page, labelKey);
    }

    /** {@code /cyberente update check}. */
    static CommandLink check() {
        return new CommandLink(UPDATE + " check", "updater.link.check");
    }
}
