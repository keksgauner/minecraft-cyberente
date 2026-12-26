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
package de.datenente.cyberente.utils.hibernate;

import java.sql.SQLNonTransientConnectionException;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.Getter;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.hibernate.TransactionException;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.BootstrapServiceRegistry;
import org.hibernate.boot.registry.BootstrapServiceRegistryBuilder;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.HikariCPSettings;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.exception.JDBCConnectionException;

/**
 * Owns the Hibernate {@link SessionFactory} and its lifecycle.
 *
 * <p>Thread-safety: configuration, {@link #reconnect()} and {@link #close()} are synchronized on
 * this instance; the current factory is published through a volatile field so worker threads can
 * open sessions without locking. Once {@link #close()} was called the connection never reconnects.
 *
 * <p>{@link #openSession()} never returns null and never reconnects inline (that would block every
 * waiting worker for the connect timeout); reconnecting is the job of the watchdog in
 * {@code Databases}.
 */
public class HibernateConnection {

    /** Connections in the pool: the DB executor has 2 threads, plus the watchdog and some headroom. */
    static final int POOL_SIZE = 4;

    /** Connections HikariCP keeps open while idle. */
    static final int MIN_IDLE = 1;

    /** The MariaDB JDBC driver, shipped by CyberEnte-Extended. */
    static final String MARIADB_DRIVER = "org.mariadb.jdbc.Driver";

    /** HikariCP integration, shipped by CyberEnte-Extended since 3.0.2. */
    static final String HIKARI_PROVIDER = "org.hibernate.hikaricp.internal.HikariCPConnectionProvider";

    @Getter
    final Logger logger;

    // guarded by this
    final Map<String, Object> connectionSettings = new HashMap<>();
    final Set<Class<?>> annotatedClasses = new LinkedHashSet<>();
    StandardServiceRegistry serviceRegistry;

    volatile SessionFactory sessionFactory;

    @Getter
    volatile boolean closed;

    public HibernateConnection(final Logger logger) {
        this.logger = logger;
    }

    public synchronized HibernateConnection addConnectionSettings(
            final String host,
            final int port,
            final String database,
            final String username,
            final String password,
            final boolean debug) {
        this.connectionSettings.put(
                JdbcSettings.JAKARTA_JDBC_URL,
                "jdbc:mariadb://" + host + ":" + port + "/" + database
                        + "?autoReconnect=true&connectTimeout=5000&socketTimeout=30000&tcpKeepAlive=true");
        // Named explicitly: without it HikariCP asks DriverManager, which does not see the driver in the
        // CyberEnte-Extended jar (own plugin classloader) and fails with "No suitable driver"
        this.connectionSettings.put(JdbcSettings.JAKARTA_JDBC_DRIVER, MARIADB_DRIVER);
        this.connectionSettings.put(JdbcSettings.JAKARTA_JDBC_USER, username);
        this.connectionSettings.put(JdbcSettings.JAKARTA_JDBC_PASSWORD, password);
        // Intentional: schema "update" keeps the tables in sync with the entities. Good enough for this
        // small plugin with two tables; a bigger schema would need real migrations (Flyway/Liquibase).
        this.connectionSettings.put(SchemaToolingSettings.JAKARTA_HBM2DDL_DATABASE_ACTION, "UPDATE");
        this.connectionSettings.put(JdbcSettings.ISOLATION, "READ_COMMITTED");
        // No AUTOCOMMIT: every unit of work runs in an explicit transaction (see fromTransaction).
        this.connectionSettings.put(JdbcSettings.POOL_SIZE, POOL_SIZE);
        // HikariCP comes with CyberEnte-Extended (all deps are compileOnly); an older Extended without it
        // keeps Hibernate's built-in pool, so the updater can still bring the new Extended
        if (hikariAvailable()) {
            this.connectionSettings.put(JdbcSettings.CONNECTION_PROVIDER, HIKARI_PROVIDER);
            this.connectionSettings.put(HikariCPSettings.HIKARI_MAX_SIZE, POOL_SIZE);
            this.connectionSettings.put(HikariCPSettings.HIKARI_MIN_IDLE_SIZE, MIN_IDLE);
        } else {
            this.logger.warning("HikariCP not found (CyberEnte-Extended too old), using Hibernate's built-in pool.");
        }
        this.connectionSettings.put(JdbcSettings.SHOW_SQL, debug);
        this.connectionSettings.put(JdbcSettings.FORMAT_SQL, debug);
        return this;
    }

    /** Whether CyberEnte-Extended ships the HikariCP integration next to Hibernate. */
    static boolean hikariAvailable() {
        try {
            Class.forName(HIKARI_PROVIDER, false, SessionFactory.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError ex) {
            return false;
        }
    }

    /** Registers an entity. Must be called before the first connect; replayed on every reconnect. */
    public synchronized HibernateConnection addAnnotatedClass(final Class<?> annotatedClass) {
        if (annotatedClass != null) {
            this.annotatedClasses.add(annotatedClass);
        }
        return this;
    }

    /**
     * Tears down the current factory (if any) and builds a fresh one from the registered settings
     * and entities.
     *
     * @return true if the new connection answers a test query; false if connecting failed or the
     *     connection was already closed
     */
    public synchronized boolean reconnect() {
        if (this.closed) {
            this.logger.fine("Database connection is closed, not reconnecting.");
            return false;
        }

        this.shutdownFactory();
        try {
            // Hibernate lives in CyberEnte-Extended and cannot see the classes of this Paper plugin (own
            // classloader): hand it ours, so it finds the entities
            final BootstrapServiceRegistry bootstrapRegistry = new BootstrapServiceRegistryBuilder()
                    .applyClassLoader(HibernateConnection.class.getClassLoader())
                    .build();
            final StandardServiceRegistryBuilder registryBuilder =
                    new StandardServiceRegistryBuilder(bootstrapRegistry);
            this.connectionSettings.forEach(registryBuilder::applySetting);
            this.serviceRegistry = registryBuilder.build();

            final MetadataSources metadataSources = new MetadataSources(this.serviceRegistry);
            this.annotatedClasses.forEach(metadataSources::addAnnotatedClass);

            this.sessionFactory = metadataSources.buildMetadata().buildSessionFactory();
            return this.test();
        } catch (Exception ex) {
            this.logger.log(Level.WARNING, "Failed to connect to database: " + ex.getMessage(), ex);
            this.shutdownFactory();
            return false;
        }
    }

    public boolean isConnected() {
        final SessionFactory factory = this.sessionFactory;
        return !this.closed && factory != null && factory.isOpen();
    }

    /**
     * Opens a new session. The caller must close it.
     *
     * @throws DatabaseUnavailableException if there is no open connection
     */
    public Session openSession() {
        if (this.closed) {
            throw new DatabaseUnavailableException("Database connection is closed.");
        }
        final SessionFactory factory = this.sessionFactory;
        if (factory == null || !factory.isOpen()) {
            throw new DatabaseUnavailableException("Database is not connected.");
        }
        try {
            return factory.openSession();
        } catch (Exception ex) {
            throw new DatabaseUnavailableException("Could not open database session.", ex);
        }
    }

    /**
     * Runs {@code work} inside a transaction (execute-around): opens a session, begins a
     * transaction, commits on success, rolls back and rethrows on failure, always closes the session.
     *
     * @throws DatabaseUnavailableException if there is no connection or it broke during the work
     */
    public <T> T fromTransaction(final Function<Session, T> work) {
        try (final Session session = this.openSession()) {
            final Transaction transaction = session.beginTransaction();
            try {
                final T result = work.apply(session);
                transaction.commit();
                return result;
            } catch (Throwable throwable) {
                this.rollbackQuietly(transaction, throwable);
                throw throwable;
            }
        } catch (JDBCConnectionException ex) {
            throw new DatabaseUnavailableException("Database connection failed: " + ex.getMessage(), ex);
        } catch (TransactionException ex) {
            // A connection that broke while it was idle already fails on begin
            if (!(ex.getCause() instanceof SQLNonTransientConnectionException)) throw ex;
            throw new DatabaseUnavailableException("Database connection failed: " + ex.getMessage(), ex);
        }
    }

    /** Like {@link #fromTransaction(Function)} without a result. */
    public void inTransaction(final Consumer<Session> work) {
        this.fromTransaction(session -> {
            work.accept(session);
            return null;
        });
    }

    void rollbackQuietly(final Transaction transaction, final Throwable cause) {
        try {
            if (transaction.isActive()) {
                transaction.rollback();
            }
        } catch (Exception rollbackEx) {
            cause.addSuppressed(rollbackEx);
        }
    }

    public boolean test() {
        final SessionFactory factory = this.sessionFactory;
        if (this.closed || factory == null || !factory.isOpen()) {
            return false;
        }

        try (final Session session = factory.openSession()) {
            final Object result =
                    session.createNativeQuery("SELECT 1", Object.class).getSingleResult();
            return result != null;
        } catch (Exception ex) {
            this.logger.log(Level.WARNING, "MySQL connection test failed: " + ex.getMessage());
            return false;
        }
    }

    /** Closes the connection for good. Afterwards {@link #reconnect()} is a no-op. */
    public synchronized void close() {
        this.closed = true;
        this.shutdownFactory();
    }

    // guarded by this
    void shutdownFactory() {
        final SessionFactory factory = this.sessionFactory;
        this.sessionFactory = null;
        if (factory != null) {
            try {
                if (factory.isOpen()) {
                    factory.close();
                }
            } catch (Exception ex) {
                this.logger.log(Level.WARNING, "Error closing SessionFactory", ex);
            }
        }

        if (this.serviceRegistry != null) {
            try {
                StandardServiceRegistryBuilder.destroy(this.serviceRegistry);
            } catch (Exception ex) {
                this.logger.log(Level.WARNING, "Error destroying ServiceRegistry", ex);
            }
            this.serviceRegistry = null;
        }
    }
}
