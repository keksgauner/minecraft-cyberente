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
package de.datenente.cyberente.hibernate.database;

import de.datenente.cyberente.hibernate.mappings.SQLGroupInventory;
import de.datenente.cyberente.inventories.GroupItems;
import de.datenente.cyberente.inventories.InventoryStore;
import de.datenente.cyberente.inventories.InventoryWrite;
import de.datenente.cyberente.inventories.StoredInventory;
import de.datenente.cyberente.inventories.WriteRule;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.UUID;
import org.hibernate.Session;

/**
 * Inventories of the world groups. Unlike the other repositories it blocks: the caller runs several steps in a row on
 * the database executor ({@code InventoryRepository}).
 */
public class GroupInventoryDatabase implements InventoryStore {

    private final HibernateConnection hibernateConnection;

    public GroupInventoryDatabase(HibernateConnection hibernateConnection) {
        this.hibernateConnection = hibernateConnection;
        this.hibernateConnection.addAnnotatedClass(SQLGroupInventory.class);
    }

    @Override
    public List<StoredInventory> load(UUID player) {
        return this.hibernateConnection.fromTransaction(session -> session
                .createNamedQuery(SQLGroupInventory.HQL_GET_LIST_BY_PLAYER_UUID, SQLGroupInventory.class)
                .setParameter("playerUuid", player.toString())
                .getResultList()
                .stream()
                .map(GroupInventoryDatabase::toStored)
                .toList());
    }

    @Override
    public Result save(InventoryWrite write) {
        return this.hibernateConnection.fromTransaction(session -> {
            SQLGroupInventory row = find(session, write);
            WriteRule rule = WriteRule.of(row == null ? null : row.getVersion(), write);
            StoredInventory before = row == null ? null : toStored(row);
            switch (rule) {
                case INSERT -> session.persist(fill(new SQLGroupInventory(), write));
                // Managed entity, flushed on commit
                case UPDATE -> fill(row, write);
                case ALREADY_STORED, OUTDATED, CONFLICT -> {}
            }
            return new Result(rule, before);
        });
    }

    /** Locks the row until the commit, so the version cannot change in between. */
    private static SQLGroupInventory find(Session session, InventoryWrite write) {
        return session.createNamedQuery(SQLGroupInventory.HQL_GET_BY_PLAYER_AND_GROUP, SQLGroupInventory.class)
                .setParameter("playerUuid", write.player().toString())
                .setParameter("groupName", write.group())
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .uniqueResult();
    }

    private static SQLGroupInventory fill(SQLGroupInventory row, InventoryWrite write) {
        row.setPlayerUuid(write.player().toString());
        row.setGroupName(write.group());
        row.setContents(write.items().contents());
        row.setLevel(write.items().level());
        row.setExp(write.items().exp());
        row.setVersion(write.version());
        return row;
    }

    private static StoredInventory toStored(SQLGroupInventory row) {
        return new StoredInventory(
                row.getGroupName(), new GroupItems(row.getContents(), row.getLevel(), row.getExp()), row.getVersion());
    }
}
