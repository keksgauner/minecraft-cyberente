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

import de.datenente.cyberente.flags.FlagData;
import de.datenente.cyberente.flags.FlagMount;
import de.datenente.cyberente.hibernate.mappings.SQLFlag;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import de.datenente.cyberente.utils.hibernate.HibernateDatabase;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import lombok.Getter;

/** Placed flags. All methods run on the database executor (ADR-004). */
@Getter
public class FlagDatabase implements HibernateDatabase {

    final HibernateConnection hibernateConnection;
    final Executor executor;

    public FlagDatabase(final HibernateConnection hibernateConnection, final Executor executor) {
        this.hibernateConnection = hibernateConnection;
        this.executor = executor;
        this.getHibernateConnection().addAnnotatedClass(SQLFlag.class);
    }

    public CompletableFuture<List<FlagData>> loadAll() {
        return this.supplyAsync(
                "load flags",
                session -> session.createNamedQuery(SQLFlag.HQL_GET_ALL, SQLFlag.class).getResultList().stream()
                        .map(FlagDatabase::toData)
                        .toList());
    }

    public CompletableFuture<Void> create(final FlagData data) {
        return this.supplyAsync("create flag", session -> {
            session.persist(new SQLFlag(
                    data.id().toString(),
                    data.world(),
                    data.x(),
                    data.y(),
                    data.z(),
                    data.yaw(),
                    data.design(),
                    data.scale(),
                    data.scaleY(),
                    data.mount().id(),
                    data.createdBy().toString(),
                    data.createdByName()));
            return null;
        });
    }

    public CompletableFuture<Boolean> delete(final UUID flagId) {
        return this.supplyAsync(
                "delete flag",
                session -> session.createMutationQuery("delete from SQLFlag f where f.flagUuid = :flagUuid")
                                .setParameter("flagUuid", flagId.toString())
                                .executeUpdate()
                        > 0);
    }

    /** All flags of a deleted world. Completes with the number of deleted flags. */
    public CompletableFuture<Integer> deleteWorld(final String worldName) {
        return this.supplyAsync(
                "delete flags of world",
                session -> session.createMutationQuery("delete from SQLFlag f where f.worldName = :worldName")
                        .setParameter("worldName", worldName)
                        .executeUpdate());
    }

    static FlagData toData(final SQLFlag flag) {
        return new FlagData(
                UUID.fromString(flag.getFlagUuid()),
                flag.getWorldName(),
                flag.getX(),
                flag.getY(),
                flag.getZ(),
                flag.getYaw(),
                flag.getDesign(),
                flag.getScale(),
                flag.getScaleY() == null ? flag.getScale() : flag.getScaleY(),
                FlagMount.parse(flag.getMount()),
                UUID.fromString(flag.getCreatedBy()),
                flag.getCreatedByName(),
                flag.getCreated());
    }
}
