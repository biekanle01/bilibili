package com.example.backend.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.common.SessionStatus;
import com.example.backend.entity.UserSession;
import com.example.backend.mapper.UserSessionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话状态校验缓存：避免每个请求都查询数据库，同时在撤销时立即失效。
 *
 * <p>缓存仅保存“是否有效”，有效期 30 秒；本地撤销会直接写入无效状态，
 * 保证单实例内撤销后立即拒绝。多实例部署时其他节点的旧缓存最多存活 30 秒，
 * 如果需要强一致，应在网关层共享会话状态或缩短 TTL。</p>
 */
@Component
@RequiredArgsConstructor
public class SessionValidator {

    private static final long CACHE_TTL_NANOS = 30_000_000_000L;

    private final UserSessionMapper sessionMapper;

    private final ConcurrentHashMap<String, CachedState> cache = new ConcurrentHashMap<>();

    public boolean isActive(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return false;
        }
        long now = System.nanoTime();
        CachedState cached = cache.get(sessionId);
        if (cached != null && now - cached.checkedAt() < CACHE_TTL_NANOS) {
            return cached.active();
        }
        UserSession session = sessionMapper.selectOne(Wrappers.<UserSession>lambdaQuery()
                .eq(UserSession::getSessionId, sessionId));
        boolean active = session != null
                && SessionStatus.ACTIVE.name().equals(session.getStatus())
                && session.getExpiresAt() != null
                && session.getExpiresAt().isAfter(LocalDateTime.now());
        cache.put(sessionId, new CachedState(active, now));
        return active;
    }

    public void markRevoked(String sessionId) {
        if (sessionId != null) {
            cache.put(sessionId, new CachedState(false, System.nanoTime()));
        }
    }

    public void invalidate(String sessionId) {
        if (sessionId != null) {
            cache.remove(sessionId);
        }
    }

    public void clearAll() {
        cache.clear();
    }

    private record CachedState(boolean active, long checkedAt) {
    }
}
