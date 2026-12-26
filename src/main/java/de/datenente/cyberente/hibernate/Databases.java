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
package de.datenente.cyberente.hibernate;

import de.datenente.cyberente.configuration.MySQLConfig;
import de.datenente.cyberente.configuration.mappings.MySQLObject;
import de.datenente.cyberente.hibernate.database.FlagDatabase;
import de.datenente.cyberente.hibernate.database.GroupInventoryDatabase;
import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;

/**
 * Owns the database connection, the repositories and the database executor.
 *
 * <p>Repository calls run on a dedicated, bounded executor owned by this class instead of
 * {@code TaskScheduler#runAsync}: the scheduler is shut down first in {@code onDisable}, which
 * would cancel/reject pending writes (e.g. lastLeave/playtime). Owning the executor lets
 * {@link #close()} drain queued work before the connection is closed, bounds parallel DB work
 * to the connection pool size and yields {@link java.util.concurrent.CompletableFuture}s directly.
 */
@Getter
public class Databases {

    static final int EXECUTOR_THREADS = 2;
    static final long SHUTDOWN_TIMEOUT_SECONDS = 5;
    /** Connection watchdog: first check after the delay, then every period. */
    static final Duration WATCHDOG_DELAY = Duration.ofSeconds(10);

    static final Duration WATCHDOG_PERIOD = Duration.ofSeconds(30);

    final HibernateConnection hibernateConnection;
    final ExecutorService executor;
    TaskHandle databaseConnectTask;

    // All databases. Created up front so their entities are registered before the first connect.
    final PlayerDatabase playerDatabase;
    final HomeDatabase homeDatabase;
    final FlagDatabase flagDatabase;
    final GroupInventoryDatabase groupInventoryDatabase;

    final Logger logger;
    final MySQLConfig mySQLConfig;
    final TaskScheduler scheduler;

    public Databases(Logger logger, MySQLConfig mySQLConfig, TaskScheduler scheduler) {
        this.logger = logger;
        this.mySQLConfig = mySQLConfig;
        this.scheduler = scheduler;
        this.hibernateConnection = new HibernateConnection(logger);
        this.executor = Executors.newFixedThreadPool(EXECUTOR_THREADS, new DatabaseThreadFactory());
        this.playerDatabase = new PlayerDatabase(this.hibernateConnection, this.executor);
        this.homeDatabase = new HomeDatabase(this.hibernateConnection, this.executor);
        this.flagDatabase = new FlagDatabase(this.hibernateConnection, this.executor);
        this.groupInventoryDatabase = new GroupInventoryDatabase(this.hibernateConnection);
    }

    public void openDatabaseConnection() {
        final MySQLObject mysqlObject = this.mySQLConfig.getStorage();

        this.hibernateConnection.addConnectionSettings(
                mysqlObject.getHost(),
                mysqlObject.getPort(),
                mysqlObject.getDatabase(),
                mysqlObject.getUsername(),
                mysqlObject.getPassword(),
                mysqlObject.isShowSql());

        boolean connected = this.hibernateConnection.reconnect();
        if (connected) {
            this.logger.info("Database connection established.");
        } else {
            this.logger.warning("Initial database connection failed. Background task will retry.");
        }
    }

    public void startDatabaseConnectTask() {
        if (this.databaseConnectTask != null && !this.databaseConnectTask.isCancelled()) {
            this.databaseConnectTask.cancel();
        }

        this.databaseConnectTask = this.scheduler.runAsyncTimer(
                handle -> {
                    try {
                        if (this.hibernateConnection.isClosed()) {
                            handle.cancel();
                            return;
                        }
                        if (!this.hibernateConnection.test()) {
                            this.logger.warning("Database connection lost! Attempting to reconnect...");
                            this.hibernateConnection.reconnect();
                        }
                    } catch (RuntimeException ex) {
                        this.logger.log(
                                Level.WARNING, "Error in database connection check task: " + ex.getMessage(), ex);
                    }
                },
                WATCHDOG_DELAY,
                WATCHDOG_PERIOD);
    }

    /**
     * Stops the watchdog, lets queued database work finish (bounded by a timeout) and closes the
     * connection for good. Work submitted afterwards fails with a DatabaseUnavailableException,
     * and in-flight work can no longer trigger a reconnect.
     */
    public void close() {
        if (this.databaseConnectTask != null) {
            this.databaseConnectTask.cancel();
        }

        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                this.logger.warning("Database tasks did not finish in time, cancelling them.");
                this.executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            this.executor.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            this.hibernateConnection.close();
        }
    }

    static final class DatabaseThreadFactory implements ThreadFactory {
        final AtomicInteger counter = new AtomicInteger();

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, "CyberEnte-DB-" + this.counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        }
    }
}
