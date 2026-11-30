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
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.Getter;
import org.hibernate.Session;

@Getter
public class PlayerDatabase implements HibernateDatabase {
    final HibernateConnection hibernateConnection;
    final Executor executor;

    public PlayerDatabase(final HibernateConnection hibernateConnection, final Executor executor) {
        this.hibernateConnection = hibernateConnection;
        this.executor = executor;
        this.getHibernateConnection().addAnnotatedClass(SQLPlayer.class);
    }

    /**
     * Join: updates name and lastJoin with a single UPDATE; only if no row was touched (first join)
     * the player is inserted. No read-modify-write, no second save.
     */
    public CompletableFuture<Void> createOrUpdate(final UUID uuid, final String name) {
        final Instant now = Instant.now();
        return this.supplyAsync("create or update player", session -> {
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
        });
    }

    public CompletableFuture<Integer> updateLastLeave(final UUID uuid) {
        final Instant now = Instant.now();
        return this.supplyAsync(
                "update last leave",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.lastLeave = :now, p.updated = :updated where p.uuid = :uuid")
                        .setParameter("now", now)
                        .setParameter("updated", LocalDateTime.now())
                        .setParameter("uuid", uuid.toString())
                        .executeUpdate());
    }

    public CompletableFuture<Integer> incrementDeaths(final UUID uuid) {
        return this.supplyAsync(
                "increment deaths",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.deaths = p.deaths + 1, p.updated = :updated"
                                        + " where p.uuid = :uuid")
                        .setParameter("updated", LocalDateTime.now())
                        .setParameter("uuid", uuid.toString())
                        .executeUpdate());
    }

    /** Adds {@code minutes} to the playtime of all given players with one UPDATE. */
    public CompletableFuture<Integer> addPlaytime(final Collection<UUID> uuids, final long minutes) {
        if (uuids.isEmpty()) return CompletableFuture.completedFuture(0);
        final List<String> uuidStrings = uuids.stream().map(UUID::toString).toList();
        return this.supplyAsync(
                "add playtime",
                session -> session.createMutationQuery(
                                "update SQLPlayer p set p.playtime = p.playtime + :minutes, p.updated = :updated"
                                        + " where p.uuid in (:uuids)")
                        .setParameter("minutes", minutes)
                        .setParameter("updated", LocalDateTime.now())
                        .setParameterList("uuids", uuidStrings)
                        .executeUpdate());
    }

    public CompletableFuture<Boolean> existPlayer(final String playerName) {
        return this.supplyAsync(
                "check if player exists",
                session -> !session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", playerName)
                        .setMaxResults(1)
                        .getResultList()
                        .isEmpty());
    }

    public CompletableFuture<List<SQLPlayer>> searchPlayer(
            final String playerName, final int firstResult, final int limit) {
        return this.supplyAsync(
                "search player",
                session -> session.createNamedQuery(SQLPlayer.HQL_GET_LIST_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", playerName + "%")
                        .setFirstResult(firstResult)
                        .setMaxResults(limit)
                        .getResultList());
    }

    public CompletableFuture<Optional<SQLPlayer>> getPlayer(final UUID uuid) {
        return this.supplyAsync("get player by uuid", session -> findByUuid(session, uuid));
    }

    public CompletableFuture<Optional<SQLPlayer>> getPlayer(final String name) {
        return this.supplyAsync(
                "get player by name",
                session -> session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_NAME, SQLPlayer.class)
                        .setParameter("name", name)
                        .setMaxResults(1)
                        .uniqueResultOptional());
    }

    /** The {@code limit} players with the most playtime, most first. */
    public CompletableFuture<List<SQLPlayer>> topByPlaytime(final int limit) {
        return this.supplyAsync(
                "load playtime top list",
                session -> session.createSelectionQuery(
                                "from SQLPlayer p order by p.playtime desc, p.name", SQLPlayer.class)
                        .setMaxResults(limit)
                        .getResultList());
    }

    /** The {@code limit} players with the most deaths, most first. */
    public CompletableFuture<List<SQLPlayer>> topByDeaths(final int limit) {
        return this.supplyAsync(
                "load death top list",
                session -> session.createSelectionQuery(
                                "from SQLPlayer p order by p.deaths desc, p.name", SQLPlayer.class)
                        .setMaxResults(limit)
                        .getResultList());
    }

    /** Number of players that ever joined. */
    public CompletableFuture<Long> countPlayers() {
        return this.supplyAsync(
                "count players",
                session -> session.createSelectionQuery("select count(p) from SQLPlayer p", Long.class)
                        .getSingleResult());
    }

    static Optional<SQLPlayer> findByUuid(final Session session, final UUID uuid) {
        return session.createNamedQuery(SQLPlayer.HQL_GET_SEARCH_BY_UUID, SQLPlayer.class)
                .setParameter("uuid", uuid.toString())
                .setMaxResults(1)
                .uniqueResultOptional();
    }
}
