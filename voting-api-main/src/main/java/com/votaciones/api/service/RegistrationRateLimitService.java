package com.votaciones.api.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RegistrationRateLimitService {

    private final int maxAttempts;
    private final long windowMillis;
    private final ConcurrentHashMap<String, Deque<Long>> attemptsByIp = new ConcurrentHashMap<>();

    public RegistrationRateLimitService(
            @Value("${app.ratelimit.register.max-attempts:5}") int maxAttempts,
            @Value("${app.ratelimit.register.window-seconds:300}") long windowSeconds) {
        this.maxAttempts = maxAttempts;
        this.windowMillis = windowSeconds * 1000L;
    }

    /**
     * Devuelve 0 si la IP puede continuar, o los segundos que debe esperar si
     * excedio el limite.
     */
    public long checkAndRecordAttempt(String clientIp) {
        String key = (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
        long now = System.currentTimeMillis();
        long cutoff = now - windowMillis;

        Deque<Long> timestamps = attemptsByIp.computeIfAbsent(key, k -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }

            if (timestamps.size() >= maxAttempts) {
                long oldest = timestamps.peekFirst();
                long retryMs = (oldest + windowMillis) - now;
                return Math.max(1L, (retryMs + 999L) / 1000L);
            }

            timestamps.addLast(now);
            return 0L;
        }
    }
}