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

import de.datenente.cyberente.hibernate.mappings.SQLHome;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import lombok.AccessLevel;
import lombok.Getter;
import org.hibernate.Session;

@Getter
public class HomeDatabase implements HibernateDatabase {

    public enum SetHomeResult {
        CREATED,
        UPDATED,
        LIMIT_REACHED
    }

    final HibernateConnection hibernateConnection;
    final Executor executor;

    /**
     * Home names per online player, for tab completion (no DB query per keystroke). An entry exists
     * while the player is online; background reloads only replace existing entries, so a reload
     * finishing after the player quit does not leak an entry.
     */
    @Getter(AccessLevel.NONE)
    final Map<UUID, List<String>> homeNameCache = new ConcurrentHashMap<>();

    public HomeDatabase(final HibernateConnection hibernateConnection, final Executor executor) {
        this.hibernateConnection = hibernateConnection;
        this.executor = executor;
        this.getHibernateConnection().addAnnotatedClass(SQLHome.class);
    }

    public CompletableFuture<List<SQLHome>> getHomes(final UUID playerUuid) {
        return this.supplyAsync("get homes", session -> findHomes(session, playerUuid));
    }

    public CompletableFuture<Optional<SQLHome>> getHome(final UUID playerUuid, final String homeName) {
        return this.supplyAsync("get home", session -> findHome(session, playerUuid, homeName));
    }

    /**
     * Creates or updates a home. Lookup, limit check and write happen in one transaction (no
     * check-then-act across sessions). Refreshes the home name cache afterwards.
     */
    public CompletableFuture<SetHomeResult> createOrUpdate(
            final UUID playerUuid,
            final String homeName,
            final String worldName,
            final double x,
            final double y,
            final double z,
            final float yaw,
            final float pitch,
            final int maxHomes) {
        final CompletableFuture<SetHomeResult> result = this.supplyAsync("create or update home", session -> {
            final Optional<SQLHome> existing = findHome(session, playerUuid, homeName);
            if (existing.isPresent()) {
                // managed entity, flushed on commit
                final SQLHome sqlHome = existing.get();
                sqlHome.setWorldName(worldName);
                sqlHome.setX(x);
                sqlHome.setY(y);
                sqlHome.setZ(z);
                sqlHome.setYaw(yaw);
                sqlHome.setPitch(pitch);
                return SetHomeResult.UPDATED;
            }

            final long count = session.createSelectionQuery(
                            "select count(h) from SQLHome h where h.playerUuid = :playerUuid", Long.class)
                    .setParameter("playerUuid", playerUuid.toString())
                    .getSingleResult();
            if (count >= maxHomes) {
                return SetHomeResult.LIMIT_REACHED;
            }

            session.persist(
                    new SQLHome(playerUuid.toString(), normalizeHomeName(homeName), worldName, x, y, z, yaw, pitch));
            return SetHomeResult.CREATED;
        });
        result.thenRun(() -> this.reloadCachedHomeNames(playerUuid));
        return result;
    }

    /** Single HQL delete. Completes with true if a home was deleted. */
    public CompletableFuture<Boolean> deleteHome(final UUID playerUuid, final String homeName) {
        final CompletableFuture<Boolean> result = this.supplyAsync(
                "delete home",
                session -> session.createMutationQuery(
                                        "delete from SQLHome h where h.playerUuid = :playerUuid and h.homeName = :homeName")
                                .setParameter("playerUuid", playerUuid.toString())
                                .setParameter("homeName", normalizeHomeName(homeName))
                                .executeUpdate()
                        > 0);
        result.thenAccept(deleted -> {
            if (deleted) this.reloadCachedHomeNames(playerUuid);
        });
        return result;
    }

    /**
     * Cached home names for tab completion, never queries synchronously. If the player has no
     * entry yet (e.g. after a plugin reload) a background load is started and an empty list returned.
     */
    public List<String> getCachedHomeNames(final UUID playerUuid) {
        final List<String> names = this.homeNameCache.get(playerUuid);
        if (names != null) return names;
        this.refreshHomeNames(playerUuid);
        return List.of();
    }

    /** Marks the player as cached (call on join) and loads the home names in the background. */
    public CompletableFuture<List<String>> refreshHomeNames(final UUID playerUuid) {
        this.homeNameCache.putIfAbsent(playerUuid, List.of());
        return this.reloadCachedHomeNames(playerUuid);
    }

    /** Drops the cache entry (call on quit). */
    public void evictHomeNames(final UUID playerUuid) {
        this.homeNameCache.remove(playerUuid);
    }

    CompletableFuture<List<String>> reloadCachedHomeNames(final UUID playerUuid) {
        return this.supplyAsync(
                        "load home names",
                        session -> findHomes(session, playerUuid).stream()
                                .map(SQLHome::getHomeName)
                                .toList())
                .thenApply(names -> {
                    this.homeNameCache.replace(playerUuid, names);
                    return names;
                });
    }

    static List<SQLHome> findHomes(final Session session, final UUID playerUuid) {
        return session.createNamedQuery(SQLHome.HQL_GET_LIST_BY_PLAYER_UUID, SQLHome.class)
                .setParameter("playerUuid", playerUuid.toString())
                .getResultList();
    }

    static Optional<SQLHome> findHome(final Session session, final UUID playerUuid, final String homeName) {
        return session.createNamedQuery(SQLHome.HQL_GET_SEARCH_BY_PLAYER_AND_NAME, SQLHome.class)
                .setParameter("playerUuid", playerUuid.toString())
                .setParameter("homeName", normalizeHomeName(homeName))
                .setMaxResults(1)
                .uniqueResultOptional();
    }

    public static String normalizeHomeName(final String homeName) {
        return homeName.trim().toLowerCase();
    }
}
