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
package de.datenente.cyberente.flags;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class FlagGridTest {

    static List<List<String>> rows(String... rows) {
        return Arrays.stream(rows)
                .map(row -> row.chars().mapToObj(c -> String.valueOf((char) c)).toList())
                .toList();
    }

    @Test
    void germanyHasThreeRunsPerColumn() {
        List<List<FlagGrid.Run<String>>> columns = FlagGrid.horizontalStripes(15, 9, List.of("black", "red", "gold"));
        assertEquals(15, columns.size());
        assertEquals(45, FlagGrid.displayCount(columns));
        assertEquals(new FlagGrid.Run<>(3, 6, "red"), columns.get(7).get(1));
    }

    @Test
    void stripesNeedNotFitThePixelGrid() {
        List<List<FlagGrid.Run<String>>> columns =
                FlagGrid.horizontalStripes(15, 9, List.of("1", "2", "3", "4", "5", "6"));
        assertEquals(1.5, columns.getFirst().getFirst().to(), 1e-9);
        assertEquals(9.0, columns.getFirst().getLast().to(), 1e-9);
    }

    @Test
    void verticalStripesOneRunPerColumn() {
        List<List<FlagGrid.Run<String>>> columns = FlagGrid.verticalStripes(15, 10, List.of("blue", "white", "red"));
        assertEquals(15, FlagGrid.displayCount(columns));
        assertEquals("blue", columns.get(4).getFirst().value());
        assertEquals("white", columns.get(5).getFirst().value());
        assertEquals("red", columns.get(14).getFirst().value());
    }

    @Test
    void rowsAreMergedPerColumn() {
        List<List<FlagGrid.Run<String>>> columns = FlagGrid.fromRows(rows(
                "RRRR", //
                "RWWR", "RWWR", "RRRR"));
        assertEquals(List.of(new FlagGrid.Run<>(0, 4, "R")), columns.get(0));
        assertEquals(
                List.of(new FlagGrid.Run<>(0, 1, "R"), new FlagGrid.Run<>(1, 3, "W"), new FlagGrid.Run<>(3, 4, "R")),
                columns.get(1));
        assertEquals(8, FlagGrid.displayCount(columns));
    }

    @Test
    void swissFlagFromTheBundledDesign() {
        List<List<FlagGrid.Run<String>>> columns = FlagGrid.fromRows(rows(
                "RRRRRRRRRR",
                "RRRRRRRRRR",
                "RRRRWWRRRR",
                "RRRRWWRRRR",
                "RRWWWWWWRR",
                "RRWWWWWWRR",
                "RRRRWWRRRR",
                "RRRRWWRRRR",
                "RRRRRRRRRR",
                "RRRRRRRRRR"));
        assertEquals(22, FlagGrid.displayCount(columns));
    }

    @Test
    void rowsMustHaveTheSameLength() {
        assertThrows(IllegalArgumentException.class, () -> FlagGrid.fromRows(rows("RR", "R")));
        assertThrows(IllegalArgumentException.class, () -> FlagGrid.fromRows(List.of()));
    }
}
