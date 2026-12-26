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
package de.datenente.cyberente.inventories;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class WriteRuleTest {

    static final InventoryWrite WRITE =
            new InventoryWrite(new UUID(0, 1), "space", new GroupItems("items", 0, 0f), 10, 20);

    @Test
    void comparesTheVersions() {
        assertEquals(WriteRule.INSERT, WriteRule.of(null, WRITE));
        assertEquals(WriteRule.UPDATE, WriteRule.of(10L, WRITE));
        // An own earlier write that never arrived was the base
        assertEquals(WriteRule.UPDATE, WriteRule.of(5L, WRITE));
        assertEquals(WriteRule.CONFLICT, WriteRule.of(15L, WRITE));
        assertEquals(WriteRule.ALREADY_STORED, WriteRule.of(20L, WRITE));
        assertEquals(WriteRule.OUTDATED, WriteRule.of(21L, WRITE));
    }

    @Test
    void lastGroupIsUnknownOnlyIfBothSignsAgree() {
        assertEquals("default", FirstGroup.decide("default", false, "default"));
        assertEquals("default", FirstGroup.decide("default", true, null));
        assertEquals("default", FirstGroup.decide("default", true, "space"));
        assertEquals(FirstGroup.UNKNOWN_GROUP, FirstGroup.decide("default", true, "default"));
    }
}
