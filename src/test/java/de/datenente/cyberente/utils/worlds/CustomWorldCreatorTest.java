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
package de.datenente.cyberente.utils.worlds;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CustomWorldCreatorTest {

    @TempDir
    Path container;

    Path level;
    Path dimensions;

    @BeforeEach
    void layout() throws IOException {
        this.level = Files.createDirectories(this.container.resolve("world"));
        Files.createFile(this.level.resolve("level.dat"));
        this.dimensions = Files.createDirectories(this.level.resolve("dimensions"));
    }

    boolean deletable(Path folder) {
        return CustomWorldCreator.isDeletableWorldFolder(folder, this.level, this.container);
    }

    @Test
    void createdWorldInDimensionsFolder() throws IOException {
        assertTrue(deletable(Files.createDirectories(this.dimensions.resolve("minecraft/mars"))));
        assertTrue(deletable(Files.createDirectories(this.dimensions.resolve("myplugin/arena"))));
    }

    @Test
    void vanillaDimensionsAreProtected() throws IOException {
        assertFalse(deletable(Files.createDirectories(this.dimensions.resolve("minecraft/overworld"))));
        assertFalse(deletable(Files.createDirectories(this.dimensions.resolve("minecraft/the_nether"))));
        assertFalse(deletable(Files.createDirectories(this.dimensions.resolve("minecraft/the_end"))));
    }

    @Test
    void onlyExactlyNamespaceAndKey() throws IOException {
        assertFalse(deletable(this.dimensions));
        assertFalse(deletable(Files.createDirectories(this.dimensions.resolve("minecraft"))));
        assertFalse(deletable(Files.createDirectories(this.dimensions.resolve("minecraft/mars/region"))));
    }

    @Test
    void legacyWorldFolderNeedsLevelDat() throws IOException {
        Path legacy = Files.createDirectories(this.container.resolve("mond"));
        assertFalse(deletable(legacy));
        Files.createFile(legacy.resolve("level.dat"));
        assertTrue(deletable(legacy));
    }

    @Test
    void neverServerFoldersOrTheLevelDirectory() throws IOException {
        assertFalse(deletable(Files.createDirectories(this.container.resolve("plugins"))));
        assertFalse(deletable(this.level));
        assertFalse(deletable(this.container));
    }
}
