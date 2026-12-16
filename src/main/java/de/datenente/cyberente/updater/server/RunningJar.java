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
package de.datenente.cyberente.updater.server;

import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Locale;
import java.util.Optional;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import org.jspecify.annotations.Nullable;

/**
 * Finds the jar the server was started with (ADR-034): the Paperclip launcher that the start script names
 * ({@code java -jar paper.jar}). Its name and folder are not known, so it is looked up in the running JVM: first
 * where the class {@code io.papermc.paperclip.Main} came from (system class loader), then the class path of the JVM
 * if it is a single jar. Only a jar whose manifest names the Paperclip main class counts, so a custom launcher or a
 * server started from {@code versions/} is never replaced. Blocking I/O (reads the manifest), async only.
 */
public final class RunningJar {

    /** Main class of the Paperclip launcher of Paper and Folia. */
    static final String PAPERCLIP_MAIN = "io.papermc.paperclip.Main";

    static final String JAR_EXTENSION = ".jar";

    private RunningJar() {}

    /** The launcher jar of the running server, if it can be found and is a Paperclip jar. */
    public static Optional<Path> find() {
        return find(
                ClassLoader.getSystemClassLoader(),
                ManagementFactory.getRuntimeMXBean().getClassPath());
    }

    static Optional<Path> find(ClassLoader systemLoader, @Nullable String classPath) {
        Optional<Path> fromClass = launcherClass(systemLoader).filter(RunningJar::isLauncher);
        if (fromClass.isPresent()) return fromClass;
        return fromClassPath(classPath).filter(RunningJar::isLauncher);
    }

    /** Where the Paperclip main class was loaded from. */
    static Optional<Path> launcherClass(ClassLoader systemLoader) {
        try {
            Class<?> main = Class.forName(PAPERCLIP_MAIN, false, systemLoader);
            CodeSource source = main.getProtectionDomain().getCodeSource();
            URL location = source == null ? null : source.getLocation();
            return location == null ? Optional.empty() : Optional.of(Path.of(location.toURI()));
        } catch (ClassNotFoundException | URISyntaxException | IllegalArgumentException | SecurityException ex) {
            // Not started with Paperclip (or not visible): try the class path
            return Optional.empty();
        }
    }

    /** The class path of the JVM with exactly one jar ({@code java -jar}). */
    static Optional<Path> fromClassPath(@Nullable String classPath) {
        if (classPath == null || classPath.isBlank() || classPath.contains(File.pathSeparator)) return Optional.empty();
        if (!classPath.toLowerCase(Locale.ROOT).endsWith(JAR_EXTENSION)) return Optional.empty();
        try {
            return Optional.of(Path.of(classPath).toAbsolutePath());
        } catch (InvalidPathException ex) {
            return Optional.empty();
        }
    }

    /** True if {@code jar} is a regular file whose manifest names the Paperclip main class. */
    public static boolean isLauncher(Path jar) {
        if (!Files.isRegularFile(jar)) return false;
        try (JarFile file = new JarFile(jar.toFile())) {
            Manifest manifest = file.getManifest();
            return manifest != null
                    && PAPERCLIP_MAIN.equals(manifest.getMainAttributes().getValue("Main-Class"));
        } catch (IOException ex) {
            return false;
        }
    }
}
