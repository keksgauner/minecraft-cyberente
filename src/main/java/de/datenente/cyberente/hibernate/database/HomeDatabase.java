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
import java.util.UUID;
import lombok.Getter;
import org.hibernate.Session;

@Getter
public class HomeDatabase implements HibernateDatabase {
    final HibernateConnection hibernateConnection;

    public HomeDatabase(final HibernateConnection hibernateConnection) {
        this.hibernateConnection = hibernateConnection;
        this.getHibernateConnection().addAnnotatedClass(SQLHome.class);
    }

    public List<SQLHome> getHomes(final UUID playerUuid) {
        return this.fromTransaction(
                "get homes",
                session -> session.createNamedQuery(SQLHome.HQL_GET_LIST_BY_PLAYER_UUID, SQLHome.class)
                        .setParameter("playerUuid", playerUuid.toString())
                        .getResultList(),
                List.of());
    }

    public SQLHome getHome(final UUID playerUuid, final String homeName) {
        return this.fromTransaction("get home", session -> findHome(session, playerUuid, homeName), null);
    }

    /** Lookup and write happen in the same transaction (no check-then-act across sessions). */
    public SQLHome createOrUpdate(
            final UUID playerUuid,
            final String homeName,
            final String worldName,
            final double x,
            final double y,
            final double z,
            final float yaw,
            final float pitch) {
        return this.fromTransaction(
                "create or update home",
                session -> {
                    SQLHome sqlHome = findHome(session, playerUuid, homeName);
                    if (sqlHome == null) {
                        sqlHome = new SQLHome(
                                playerUuid.toString(), normalizeHomeName(homeName), worldName, x, y, z, yaw, pitch);
                        session.persist(sqlHome);
                        return sqlHome;
                    }
                    // managed entity, flushed on commit
                    sqlHome.setWorldName(worldName);
                    sqlHome.setX(x);
                    sqlHome.setY(y);
                    sqlHome.setZ(z);
                    sqlHome.setYaw(yaw);
                    sqlHome.setPitch(pitch);
                    return sqlHome;
                },
                null);
    }

    /** Single HQL delete. Returns true if a home was deleted. */
    public boolean deleteHome(final UUID playerUuid, final String homeName) {
        return this.fromTransaction(
                "delete home",
                session -> session.createMutationQuery(
                                        "delete from SQLHome h where h.playerUuid = :playerUuid and h.homeName = :homeName")
                                .setParameter("playerUuid", playerUuid.toString())
                                .setParameter("homeName", normalizeHomeName(homeName))
                                .executeUpdate()
                        > 0,
                false);
    }

    static SQLHome findHome(final Session session, final UUID playerUuid, final String homeName) {
        return session.createNamedQuery(SQLHome.HQL_GET_SEARCH_BY_PLAYER_AND_NAME, SQLHome.class)
                .setParameter("playerUuid", playerUuid.toString())
                .setParameter("homeName", normalizeHomeName(homeName))
                .setMaxResults(1)
                .uniqueResultOptional()
                .orElse(null);
    }

    public static String normalizeHomeName(final String homeName) {
        return homeName.trim().toLowerCase();
    }
}
