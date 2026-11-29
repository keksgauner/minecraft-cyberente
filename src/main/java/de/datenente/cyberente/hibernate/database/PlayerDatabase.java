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
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Collection;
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

    /**
     * Join: updates name and lastJoin with a single UPDATE; only if no row was touched (first join)
     * the player is inserted. No read-modify-write, no second save.
     */
    public void createOrUpdate(final UUID uuid, final String name) {
        final Instant now = Instant.now();
        this.fromTransaction(
                "create or update player",
                session -> {
                    final int updated = session.createMutationQuery(
                                    "update SQLPlayer p set p.name = :name, p.lastJoin = :now, p.updated = :updated"
                                            + " where p.uuid = :uuid")
                            .setParameter("name", name)
                            .setParameter("now", now)
                            .setParameter("updated", LocalDateTime.now())
                            .setParameter("uuid", uuid.toString())
                            .executeUpdate();
                    if (updated == 0) {
                        final SQLPlayer sqlPlayer = new SQLPlayer(uuid.toString(), name);
                        sqlPlayer.setLastJoin(now);
                        session.persist(sqlPlayer);
                    }
                    return null;
                },
                null);
    }

    public void updateLastLeave(final UUID uuid) {
        this.fromTransaction(
                "update last leave",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.lastLeave = :now, p.updated = :updated where p.uuid = :uuid")
                        .setParameter("now", Instant.now())
                        .setParameter("updated", LocalDateTime.now())
                        .setParameter("uuid", uuid.toString())
                        .executeUpdate(),
                0);
    }

    public void incrementDeaths(final UUID uuid) {
        this.fromTransaction(
                "increment deaths",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.deaths = p.deaths + 1, p.updated = :updated"
                                        + " where p.uuid = :uuid")
                        .setParameter("updated", LocalDateTime.now())
                        .setParameter("uuid", uuid.toString())
                        .executeUpdate(),
                0);
    }

    /** Adds {@code minutes} to the playtime of all given players with one UPDATE. */
    public void addPlaytime(final Collection<UUID> uuids, final long minutes) {
        if (uuids.isEmpty()) return;
        final List<String> uuidStrings = uuids.stream().map(UUID::toString).toList();
        this.fromTransaction(
                "add playtime",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.playtime = p.playtime + :minutes, p.updated = :updated"
                                        + " where p.uuid in (:uuids)")
                        .setParameter("minutes", minutes)
                        .setParameter("updated", LocalDateTime.now())
                        .setParameterList("uuids", uuidStrings)
                        .executeUpdate(),
                0);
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

    static SQLPlayer findByUuid(final Session session, final UUID uuid) {
        return session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_UUID, SQLPlayer.class)
                .setParameter("uuid", uuid.toString())
                .setMaxResults(1)
                .uniqueResultOptional()
                .orElse(null);
    }
}
