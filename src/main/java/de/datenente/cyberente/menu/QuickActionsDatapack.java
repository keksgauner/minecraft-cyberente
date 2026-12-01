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

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;

/**
 * A small datapack in the main world that puts a dialog into the quick actions
 * ({@code minecraft:quick_actions}): Java players open it with the quick actions key, Bedrock players
 * with {@code /geyser quickactions}. Its button sends the custom click {@link QuickMenu#OPEN_ACTION},
 * {@code QuickMenuListener} then opens the quick menu.
 *
 * <p>Dialogs in the registry need a bootstrapper ({@code paper-plugin.yml}); a datapack does not.
 * Texts come from messages.json, so the files are written again when they change. Datapacks are
 * loaded on server start: a new or changed pack is active after the next restart.
 */
public final class QuickActionsDatapack {

    /** Folder of the pack in {@code <world>/datapacks}. */
    static final String FOLDER = "cyberente-menu";

    /** First data pack format with {@code min_format}/{@code max_format}, no {@code pack_format} needed. */
    static final int MIN_FORMAT = 82;

    /** Open upwards: the pack only uses a dialog and a tag. */
    static final int MAX_FORMAT = 1000;

    static final String META_FILE = "pack.mcmeta";
    static final String DIALOG_FILE = "data/cyberente/dialog/menu.json";
    static final String TAG_FILE = "data/minecraft/tags/dialog/quick_actions.json";

    private QuickActionsDatapack() {}

    /**
     * Writes missing or changed files. Blocking IO: call async.
     *
     * @param datapacksFolder the {@code datapacks} folder of the main world
     * @return whether a file was written (then a restart is needed)
     */
    public static boolean install(Path datapacksFolder, Messages messages, Logger logger) {
        Path pack = datapacksFolder.resolve(FOLDER);
        boolean changed = false;
        for (Map.Entry<String, JsonObject> file : files(messages).entrySet()) {
            Path path = pack.resolve(file.getKey());
            Optional<JsonObject> current = JsonFiles.file(path, logger);
            if (current.isPresent() && current.get().equals(file.getValue())) continue;
            JsonFiles.write(path, file.getValue(), logger);
            changed = true;
        }
        if (changed) logger.info("Quick actions datapack written to " + pack + ", active after the next restart.");
        return changed;
    }

    /** The files of the pack, by path inside the pack folder. */
    static Map<String, JsonObject> files(Messages messages) {
        Map<String, JsonObject> files = new LinkedHashMap<>();
        files.put(META_FILE, meta(messages));
        files.put(DIALOG_FILE, dialog(messages));
        files.put(TAG_FILE, tag());
        return files;
    }

    static JsonObject meta(Messages messages) {
        JsonObject pack = new JsonObject();
        pack.add("description", component(messages, "menu.quick.description"));
        pack.addProperty("min_format", MIN_FORMAT);
        pack.addProperty("max_format", MAX_FORMAT);
        JsonObject root = new JsonObject();
        root.add("pack", pack);
        return root;
    }

    /** A notice dialog with one button that asks the server to open the quick menu. */
    static JsonObject dialog(Messages messages) {
        JsonObject body = new JsonObject();
        body.addProperty("type", "minecraft:plain_message");
        body.add("contents", component(messages, "menu.quick.body"));
        JsonArray bodies = new JsonArray();
        bodies.add(body);

        JsonObject click = new JsonObject();
        click.addProperty("type", "minecraft:custom");
        click.addProperty("id", QuickMenu.OPEN_ACTION.asString());
        JsonObject button = new JsonObject();
        button.add("label", component(messages, "menu.quick.open"));
        button.add("action", click);

        JsonObject dialog = new JsonObject();
        dialog.addProperty("type", "minecraft:notice");
        dialog.add("title", component(messages, "menu.quick.title"));
        dialog.add("external_title", component(messages, "menu.quick.open"));
        dialog.add("body", bodies);
        dialog.add("action", button);
        return dialog;
    }

    static JsonObject tag() {
        JsonArray values = new JsonArray();
        values.add(QuickMenu.OPEN_ACTION.asString());
        JsonObject tag = new JsonObject();
        tag.add("values", values);
        return tag;
    }

    static JsonElement component(Messages messages, String key) {
        return GsonComponentSerializer.gson().serializeToTree(messages.text(key));
    }
}
