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
package de.datenente.cyberente.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import de.datenente.cyberente.messages.Messages;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuickActionsDatapackTest {

    static final Logger LOGGER = Logger.getLogger(QuickActionsDatapackTest.class.getName());

    @Test
    void quickActionsTagPointsToTheDialog() {
        Map<String, JsonObject> files = QuickActionsDatapack.files(Messages.bundled(LOGGER));
        JsonObject tag = files.get(QuickActionsDatapack.TAG_FILE);
        assertEquals("cyberente:menu", tag.getAsJsonArray("values").get(0).getAsString());
        // The dialog file name is the id in the tag
        assertTrue(QuickActionsDatapack.DIALOG_FILE.endsWith("cyberente/dialog/menu.json"));
    }

    @Test
    void dialogButtonSendsTheOpenAction() {
        JsonObject dialog = QuickActionsDatapack.dialog(Messages.bundled(LOGGER));
        assertEquals("minecraft:notice", dialog.get("type").getAsString());
        JsonObject click = dialog.getAsJsonObject("action").getAsJsonObject("action");
        assertEquals("minecraft:custom", click.get("type").getAsString());
        assertEquals(QuickMenu.OPEN_ACTION.asString(), click.get("id").getAsString());
    }

    @Test
    void metaDeclaresTheFormatRange() {
        JsonObject pack = QuickActionsDatapack.meta(Messages.bundled(LOGGER)).getAsJsonObject("pack");
        assertEquals(QuickActionsDatapack.MIN_FORMAT, pack.get("min_format").getAsInt());
        assertTrue(pack.get("max_format").getAsInt() > QuickActionsDatapack.MIN_FORMAT);
    }

    @Test
    void writesOnlyWhenSomethingChanged(@TempDir Path datapacks) {
        Messages messages = Messages.bundled(LOGGER);
        assertTrue(QuickActionsDatapack.install(datapacks, messages, LOGGER));
        Path pack = datapacks.resolve(QuickActionsDatapack.FOLDER);
        assertTrue(Files.exists(pack.resolve(QuickActionsDatapack.META_FILE)));
        assertTrue(Files.exists(pack.resolve(QuickActionsDatapack.DIALOG_FILE)));
        assertTrue(Files.exists(pack.resolve(QuickActionsDatapack.TAG_FILE)));
        assertFalse(QuickActionsDatapack.install(datapacks, messages, LOGGER));
    }
}
