package com.example.backend.security;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 进程内滑动窗口限流。用于密码重置等敏感接口，避免引入额外基础设施。
 * 多实例部署时各实例独立计数，作为基础防护，生产可替换为集中式限流。
 */
@Component
public class InMemoryRateLimiter {

    private final ConcurrentHashMap<String, Deque<Long>> windows = new ConcurrentHashMap<>();

    public boolean tryAcquire(String key, int maxRequests, long windowSeconds) {
        if (maxRequests <= 0 || windowSeconds <= 0) {
            return true;
        }
        long now = System.currentTimeMillis();
        long cutoff = now - windowSeconds * 1000L;
        Deque<Long> window = windows.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && window.peekFirst() < cutoff) {
                window.pollFirst();
            }
            if (window.size() >= maxRequests) {
                return false;
            }
            window.addLast(now);
        }
        return true;
    }
}
