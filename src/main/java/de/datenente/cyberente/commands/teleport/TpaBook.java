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
package de.datenente.cyberente.commands.teleport;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;

/**
 * Open {@code /tpa} and {@code /tpahere} requests and the cooldown of the requesters, without any Bukkit API (tested
 * without a server). Thread-safe: commands of different players run on different region threads (Folia). Times are
 * {@link System#nanoTime()} values.
 */
public final class TpaBook {

    /** Who goes to whom. */
    public enum Direction {
        /** {@code /tpa}: the requester goes to the target. */
        TO_TARGET,
        /** {@code /tpahere}: the target comes to the requester. */
        HERE
    }

    /**
     * One request.
     *
     * @param requester who asked
     * @param target who is asked
     * @param direction who goes to whom
     * @param created time of the request
     * @param number increasing, the latest request has the highest
     */
    public record Request(
            UUID requester, String requesterName, UUID target, Direction direction, long created, long number) {

        /** Who is teleported. */
        public UUID mover() {
            return this.direction == Direction.HERE ? this.target : this.requester;
        }

        /** To whom. */
        public UUID destination() {
            return this.direction == Direction.HERE ? this.requester : this.target;
        }
    }

    final long timeoutNanos;
    final long cooldownNanos;
    /** Requests by target, then by requester: one request per pair, a new one replaces the old. */
    final Map<UUID, Map<UUID, Request>> requests = new ConcurrentHashMap<>();

    final Map<UUID, Long> lastRequest = new ConcurrentHashMap<>();
    final AtomicLong numbers = new AtomicLong();

    public TpaBook(long timeoutNanos, long cooldownNanos) {
        this.timeoutNanos = timeoutNanos;
        this.cooldownNanos = cooldownNanos;
    }

    /** Nanoseconds the requester still has to wait, 0 if he may ask now. */
    public long cooldownLeft(UUID requester, long now) {
        Long last = this.lastRequest.get(requester);
        if (last == null) return 0;
        return Math.max(0, this.cooldownNanos - (now - last));
    }

    /** Adds (or replaces) the request of {@code requester} to {@code target} and starts the cooldown. */
    public Request add(UUID requester, String requesterName, UUID target, Direction direction, long now) {
        Request request = new Request(requester, requesterName, target, direction, now, this.numbers.incrementAndGet());
        this.requests.computeIfAbsent(target, key -> new ConcurrentHashMap<>()).put(requester, request);
        this.lastRequest.put(requester, now);
        return request;
    }

    /**
     * Takes a request to {@code target} out of the book: the one from {@code requester}, or the latest without one.
     * Expired requests are dropped and never returned.
     */
    public Optional<Request> take(UUID target, @Nullable UUID requester, long now) {
        Map<UUID, Request> open = this.requests.get(target);
        if (open == null) return Optional.empty();
        open.values().removeIf(request -> expired(request, now));
        Optional<Request> found = requester == null
                ? open.values().stream().max(Comparator.comparingLong(Request::number))
                : Optional.ofNullable(open.get(requester));
        found.ifPresent(request -> open.remove(request.requester(), request));
        return found;
    }

    /**
     * Takes the request with {@code number} from {@code requester} to {@code target} (the button of exactly that
     * request). Empty if it expired, was answered or was replaced by a newer request of the requester (a button of an
     * old {@code /tpa} must not accept a new {@code /tpahere}); a replacing request stays open.
     */
    public Optional<Request> take(UUID target, UUID requester, long number, long now) {
        Map<UUID, Request> open = this.requests.get(target);
        if (open == null) return Optional.empty();
        open.values().removeIf(request -> expired(request, now));
        Request request = open.get(requester);
        if (request == null || request.number() != number || !open.remove(requester, request)) return Optional.empty();
        return Optional.of(request);
    }

    /** Whether an open request from {@code requester} to {@code target} exists. */
    public boolean has(UUID target, UUID requester, long now) {
        Map<UUID, Request> open = this.requests.get(target);
        Request request = open == null ? null : open.get(requester);
        return request != null && !expired(request, now);
    }

    /** Removes the request if it is still open and expired; true if it was removed (for the expiry notice). */
    public boolean expire(Request request, long now) {
        if (!expired(request, now)) return false;
        Map<UUID, Request> open = this.requests.get(request.target());
        return open != null && open.remove(request.requester(), request);
    }

    boolean expired(Request request, long now) {
        return now - request.created() >= this.timeoutNanos;
    }

    /** Forgets every request from or to the player (quit); returns them. */
    public List<Request> removeAll(UUID player) {
        List<Request> removed = new ArrayList<>();
        Map<UUID, Request> toPlayer = this.requests.remove(player);
        if (toPlayer != null) removed.addAll(toPlayer.values());
        for (Map<UUID, Request> open : this.requests.values()) {
            Request fromPlayer = open.remove(player);
            if (fromPlayer != null) removed.add(fromPlayer);
        }
        this.lastRequest.remove(player);
        return removed;
    }
}
