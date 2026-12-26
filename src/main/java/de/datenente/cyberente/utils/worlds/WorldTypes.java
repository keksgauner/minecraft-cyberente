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
package de.datenente.cyberente.utils.worlds;

import de.datenente.cyberente.utils.worlds.generators.LuckyBlockGenerator;
import de.datenente.cyberente.utils.worlds.generators.MarsGenerator;
import de.datenente.cyberente.utils.worlds.generators.MoonGenerator;
import de.datenente.cyberente.utils.worlds.generators.MultiNoiseGenerator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import org.jspecify.annotations.Nullable;

/**
 * All kinds of worlds. A plugin that builds on CyberEnte registers its own in its {@code onEnable}: the worlds of
 * {@code worlds.json} are loaded after all plugins are enabled. For worlds of {@code bukkit.yml} that plugin also needs
 * {@code load: STARTUP}, the server creates them before it enables the others.
 */
public final class WorldTypes {

    /** The vanilla terrain, also for worlds without a type in {@code worlds.json}. */
    public static final WorldType NONE = new WorldType("NONE", null, false);

    private final List<WorldType> types = new CopyOnWriteArrayList<>(List.of(NONE));

    /** With the types of CyberEnte. */
    public static WorldTypes bundled() {
        WorldTypes types = new WorldTypes();
        types.register(new WorldType("MOON", new MoonGenerator(), true));
        types.register(new WorldType("MARS", new MarsGenerator(), true));
        types.register(new WorldType("LUCKY_BLOCK", new LuckyBlockGenerator(), false));
        types.register(new WorldType("TEST", new MultiNoiseGenerator(), false));
        return types;
    }

    /**
     * Adds a type.
     *
     * @throws IllegalArgumentException if the id is taken
     */
    public synchronized void register(WorldType type) {
        if (find(type.id()).isPresent()) throw new IllegalArgumentException("World type " + type.id() + " exists");
        this.types.add(type);
    }

    /** The type with this id, ignoring case; without an id {@link #NONE}. */
    public Optional<WorldType> find(@Nullable String id) {
        if (id == null) return Optional.of(NONE);
        return this.types.stream()
                .filter(type -> type.id().equalsIgnoreCase(id))
                .findFirst();
    }

    /** The ids in the order they were added. */
    public List<String> ids() {
        return this.types.stream().map(WorldType::id).toList();
    }
}
