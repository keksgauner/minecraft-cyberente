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

import java.util.function.Function;
import java.util.logging.Level;
import org.hibernate.Session;

public interface HibernateDatabase {
    HibernateConnection getHibernateConnection();

    /**
     * Runs {@code work} in a transaction and returns its result, or logs the failure and returns
     * {@code fallback}.
     */
    default <T> T fromTransaction(final String action, final Function<Session, T> work, final T fallback) {
        try {
            return this.getHibernateConnection().fromTransaction(work);
        } catch (DatabaseUnavailableException ex) {
            this.getHibernateConnection().getLogger().warning("Could not " + action + ": " + ex.getMessage());
        } catch (RuntimeException ex) {
            this.getHibernateConnection().getLogger().log(Level.SEVERE, "Could not " + action + "!", ex);
        }
        return fallback;
    }
}
