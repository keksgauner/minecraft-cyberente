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
package de.datenente.cyberente.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.updater.Credentials;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SecretsConfigTest {

    static final Logger LOGGER = Logger.getLogger(SecretsConfigTest.class.getName());

    @Test
    void newFileHasEmptyTemplatesAndIsOwnerOnly(@TempDir Path folder) throws IOException {
        SecretsConfig config = new SecretsConfig(LOGGER, folder);
        assertTrue(config.getCredentials().names().isEmpty());
        Path file = folder.resolve(SecretsConfig.FILE_NAME);
        assertTrue(Files.readString(file, StandardCharsets.UTF_8).contains("\"vorlage-github\""));
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            assertFalse(Files.getPosixFilePermissions(file).contains(PosixFilePermission.OTHERS_READ));
            assertFalse(Files.getPosixFilePermissions(file).contains(PosixFilePermission.GROUP_READ));
        }
    }

    @Test
    void tokensAreReadAndBrokenOnesSkipped(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve(SecretsConfig.FILE_NAME), """
                {
                  "secrets": {
                    "github": { "service": "github", "token": "ghp_abc" },
                    "site": { "service": "url", "token": "k1", "host": "Downloads.example.org", "scheme": "" },
                    "nohost": { "service": "url", "token": "k2" },
                    "space": { "service": "github", "token": "a b" },
                    "odd": { "service": "ftp", "token": "x" },
                    "empty": { "service": "modrinth", "token": "" }
                  }
                }
                """, StandardCharsets.UTF_8);
        Credentials credentials = new SecretsConfig(LOGGER, folder).getCredentials();
        assertEquals(List.of("github", "site"), credentials.names());
        assertEquals(
                "k1",
                credentials
                        .forSource(
                                Credentials.Service.URL,
                                "site",
                                java.net.URI.create("https://downloads.example.org/x.jar"))
                        .orElseThrow()
                        .value());
    }

    @Test
    void oldSecretsJsonIsRenamed(@TempDir Path folder) throws IOException {
        String content = "{\"secrets\": {\"github-privat\": {\"service\": \"github\", \"token\": \"abc\"}}}";
        Files.writeString(folder.resolve(SecretsConfig.OLD_FILE_NAME), content, StandardCharsets.UTF_8);
        SecretsConfig config = new SecretsConfig(LOGGER, folder);
        assertFalse(Files.exists(folder.resolve(SecretsConfig.OLD_FILE_NAME)));
        Path renamed = folder.resolve(SecretsConfig.FILE_NAME);
        assertEquals(content, Files.readString(renamed, StandardCharsets.UTF_8));
        assertEquals(List.of("github-privat"), config.getCredentials().names());
        if (Files.getFileStore(renamed).supportsFileAttributeView("posix")) {
            assertEquals(SecretsConfig.OWNER_ONLY, Files.getPosixFilePermissions(renamed));
        }
    }

    @Test
    void newFileWinsOverTheOldOne(@TempDir Path folder) throws IOException {
        Files.writeString(folder.resolve(SecretsConfig.OLD_FILE_NAME), "{}", StandardCharsets.UTF_8);
        Files.writeString(folder.resolve(SecretsConfig.FILE_NAME), "{\"secrets\": {}}", StandardCharsets.UTF_8);
        SecretsConfig.renameOldFile(LOGGER, folder);
        assertTrue(Files.exists(folder.resolve(SecretsConfig.OLD_FILE_NAME)));
        assertEquals("{\"secrets\": {}}", Files.readString(folder.resolve(SecretsConfig.FILE_NAME)));
    }
}
