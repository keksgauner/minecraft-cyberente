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

import de.datenente.cyberente.hibernate.mappings.SQLPlayer;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import org.hibernate.Session;

@Getter
public class PlayerDatabase implements HibernateDatabase {
    final HibernateConnection hibernateConnection;

    public PlayerDatabase(final HibernateConnection hibernateConnection) {
        this.hibernateConnection = hibernateConnection;
        this.getHibernateConnection().addAnnotatedClass(SQLPlayer.class);
    }

    public SQLPlayer createOrUpdate(final UUID uuid, final String name) {
        return this.fromTransaction(
                "create or update player",
                session -> {
                    final SQLPlayer existing = findByUuid(session, uuid);
                    if (existing == null) {
                        final SQLPlayer sqlPlayer = new SQLPlayer(uuid.toString(), name);
                        session.persist(sqlPlayer);
                        return sqlPlayer;
                    }
                    // managed entity, flushed on commit
                    existing.setName(name);
                    return existing;
                },
                null);
    }

    public boolean existPlayer(final String playerName) {
        return this.fromTransaction(
                "check if player exists",
                session -> !session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", playerName)
                        .setMaxResults(1)
                        .getResultList()
                        .isEmpty(),
                false);
    }

    public List<SQLPlayer> searchPlayer(final String playerName, final int firstResult, final int limit) {
        return this.fromTransaction(
                "search player",
                session -> session.createNamedQuery(SQLPlayer.HQL_GET_LIST_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", playerName + "%")
                        .setFirstResult(firstResult)
                        .setMaxResults(limit)
                        .getResultList(),
                List.of());
    }

    public SQLPlayer getPlayer(final UUID uuid) {
        return this.fromTransaction("get player by uuid", session -> findByUuid(session, uuid), null);
    }

    public SQLPlayer getPlayer(final String name) {
        return this.fromTransaction(
                "get player by name",
                session -> session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", name)
                        .setMaxResults(1)
                        .uniqueResultOptional()
                        .orElse(null),
                null);
    }

    public void savePlayer(final SQLPlayer player) {
        this.fromTransaction("save player", session -> session.merge(player), null);
    }

    static SQLPlayer findByUuid(final Session session, final UUID uuid) {
        return session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_UUID, SQLPlayer.class)
                .setParameter("uuid", uuid.toString())
                .setMaxResults(1)
                .uniqueResultOptional()
                .orElse(null);
    }
}
