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
import de.datenente.cyberente.hibernate.database.HomeDatabase;
import de.datenente.cyberente.hibernate.database.PlayerDatabase;
import de.datenente.cyberente.scheduler.TaskHandle;
import de.datenente.cyberente.scheduler.TaskScheduler;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.time.Duration;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;

@Getter
public class Databases {

    final HibernateConnection hibernateConnection;
    TaskHandle databaseConnectTask;

    // All databases. Created up front so their entities are registered before the first connect.
    final PlayerDatabase playerDatabase;
    final HomeDatabase homeDatabase;

    final Logger logger;
    final MySQLConfig mySQLConfig;
    final TaskScheduler scheduler;

    public Databases(Logger logger, MySQLConfig mySQLConfig, TaskScheduler scheduler) {
        this.logger = logger;
        this.mySQLConfig = mySQLConfig;
        this.scheduler = scheduler;
        this.hibernateConnection = new HibernateConnection(logger);
        this.playerDatabase = new PlayerDatabase(this.hibernateConnection);
        this.homeDatabase = new HomeDatabase(this.hibernateConnection);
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
                    } catch (Throwable t) {
                        this.logger.log(Level.WARNING, "Error in database connection check task: " + t.getMessage(), t);
                    }
                },
                Duration.ofSeconds(10),
                Duration.ofSeconds(30));
    }

    /** Stops the watchdog and closes the connection for good (no reconnect afterwards). */
    public void close() {
        if (this.databaseConnectTask != null) {
            this.databaseConnectTask.cancel();
        }
        this.hibernateConnection.close();
    }
}
