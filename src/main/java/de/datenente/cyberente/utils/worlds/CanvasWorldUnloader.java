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

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;

/**
 * Canvas: {@code Server#unloadWorldAsync(World, boolean, callback)}. The callback receives a
 * {@code WorldUnloadResult} enum, {@code SUCCESS} on success (see docs.canvasmc.io, "World Loading").
 *
 * <p>Accessed via reflection so the plugin keeps compiling against folia-api/paper-api without a
 * Canvas dependency; Paper is the primary platform.
 */
public final class CanvasWorldUnloader implements WorldUnloader {

    static final String METHOD_NAME = "unloadWorldAsync";
    static final String SUCCESS = "SUCCESS";

    final Method unloadMethod;
    final Class<?> callbackType;
    final Logger logger;

    CanvasWorldUnloader(Method unloadMethod, Logger logger) {
        this.unloadMethod = unloadMethod;
        this.callbackType = unloadMethod.getParameterTypes()[2];
        this.logger = logger;
    }

    /** @return the Canvas unloader if the running server provides the Canvas world unload API */
    public static Optional<WorldUnloader> detect(Logger logger) {
        return findUnloadMethod(Bukkit.getServer().getClass()).map(method -> new CanvasWorldUnloader(method, logger));
    }

    static Optional<Method> findUnloadMethod(Class<?> serverClass) {
        return Arrays.stream(serverClass.getMethods())
                .filter(method -> method.getName().equals(METHOD_NAME))
                .filter(method -> {
                    Class<?>[] params = method.getParameterTypes();
                    return params.length == 3
                            && params[0] == World.class
                            && params[1] == boolean.class
                            && params[2].isInterface();
                })
                .findFirst();
    }

    @Override
    public CompletableFuture<Boolean> unload(World world, boolean save) {
        CompletableFuture<Boolean> result = new CompletableFuture<>();
        Object callback = Proxy.newProxyInstance(
                this.callbackType.getClassLoader(), new Class<?>[] {this.callbackType}, (proxy, method, args) -> {
                    // The callback and Object.equals both get exactly one argument
                    Object argument = args != null && args.length > 0 ? args[0] : null;
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "equals" -> proxy == argument;
                            case "hashCode" -> System.identityHashCode(proxy);
                            default -> "CanvasWorldUnloadCallback";
                        };
                    }
                    Object unloadResult = argument;
                    boolean success = unloadResult != null && SUCCESS.equals(String.valueOf(unloadResult));
                    if (!success) {
                        this.logger.warning("Canvas could not unload world " + world.getName() + ": " + unloadResult);
                    }
                    result.complete(success);
                    return null;
                });

        try {
            Server server = Bukkit.getServer();
            this.unloadMethod.invoke(server, world, save, callback);
        } catch (InvocationTargetException ex) {
            result.completeExceptionally(ex.getCause());
        } catch (IllegalAccessException | RuntimeException ex) {
            result.completeExceptionally(ex);
        }
        return result;
    }
}
