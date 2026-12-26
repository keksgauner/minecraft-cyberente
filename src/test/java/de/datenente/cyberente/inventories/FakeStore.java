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
package de.datenente.cyberente.inventories;

import de.datenente.cyberente.utils.hibernate.DatabaseUnavailableException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The table in memory. Decides with {@link WriteRule} like the real one. */
final class FakeStore implements InventoryStore {

    record Key(UUID player, String group) {}

    final Map<Key, StoredInventory> rows = new HashMap<>();
    /** The database does not answer. */
    boolean down;
    /** Only saving fails, for example because the items are too large. */
    boolean savingFails;
    /** The commit succeeds, but the server dies before it hears about it. */
    boolean crashAfterCommit;

    @Override
    public List<StoredInventory> load(UUID player) {
        if (this.down) throw new DatabaseUnavailableException("down");
        return this.rows.entrySet().stream()
                .filter(row -> row.getKey().player().equals(player))
                .map(Map.Entry::getValue)
                .toList();
    }

    @Override
    public Result save(InventoryWrite write) {
        if (this.down) throw new DatabaseUnavailableException("down");
        if (this.savingFails) throw new IllegalStateException("too large");
        Key key = new Key(write.player(), write.group());
        StoredInventory before = this.rows.get(key);
        WriteRule rule = WriteRule.of(before == null ? null : before.version(), write);
        if (rule == WriteRule.INSERT || rule == WriteRule.UPDATE) {
            this.rows.put(key, new StoredInventory(write.group(), write.items(), write.version()));
        }
        if (this.crashAfterCommit) throw new IllegalStateException("crash");
        return new Result(rule, before);
    }

    void put(UUID player, String group, String contents, long version) {
        this.rows.put(new Key(player, group), new StoredInventory(group, new GroupItems(contents, 0, 0f), version));
    }

    /** Contents of a row, null if there is none. */
    String contents(UUID player, String group) {
        StoredInventory row = this.rows.get(new Key(player, group));
        return row == null ? null : row.items().contents();
    }
}
