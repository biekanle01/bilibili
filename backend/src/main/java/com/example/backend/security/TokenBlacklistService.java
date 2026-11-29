package com.example.backend.security;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.backend.entity.TokenBlacklistEntry;
import com.example.backend.mapper.TokenBlacklistMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Access Token 黑名单：按 jti 撤销，内存缓存 + 数据库持久化。
 * 缓存命中可避免每请求查询；撤销时立即写入缓存保证当前实例即时生效。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final TokenBlacklistMapper blacklistMapper;

    private final Map<String, LocalDateTime> cache = new ConcurrentHashMap<>();

    public void revoke(String jti, long userId, String sessionId, LocalDateTime expiresAt) {
        if (jti == null || jti.isBlank() || expiresAt == null || !expiresAt.isAfter(LocalDateTime.now())) {
            return;
        }
        TokenBlacklistEntry entry = new TokenBlacklistEntry();
        entry.setJti(jti);
        entry.setUserId(userId);
        entry.setSessionId(sessionId);
        entry.setExpiresAt(expiresAt);
        try {
            blacklistMapper.insert(entry);
        } catch (DuplicateKeyException ignored) {
            // 重复撤销视为成功
        }
        cache.put(jti, expiresAt);
    }

    public boolean isRevoked(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cachedExpiry = cache.get(jti);
        if (cachedExpiry != null) {
            if (cachedExpiry.isAfter(now)) {
                return true;
            }
            cache.remove(jti);
        }
        TokenBlacklistEntry entry = blacklistMapper.selectOne(Wrappers.<TokenBlacklistEntry>lambdaQuery()
                .eq(TokenBlacklistEntry::getJti, jti)
                .gt(TokenBlacklistEntry::getExpiresAt, now));
        if (entry == null) {
            return false;
        }
        cache.put(jti, entry.getExpiresAt());
        return true;
    }

    /**
     * 每小时清理已自然过期的黑名单记录。
     */
    @Scheduled(fixedDelayString = "${app.auth.blacklist-cleanup-interval-ms:3600000}",
            initialDelayString = "${app.auth.blacklist-cleanup-initial-delay-ms:60000}")
    public void cleanupExpired() {
        LocalDateTime now = LocalDateTime.now();
        try {
            int deleted = blacklistMapper.delete(Wrappers.<TokenBlacklistEntry>lambdaQuery()
                    .lt(TokenBlacklistEntry::getExpiresAt, now));
            cache.entrySet().removeIf(item -> !item.getValue().isAfter(now));
            if (deleted > 0) {
                log.info("已清理过期 Token 黑名单记录：{} 条", deleted);
            }
        } catch (RuntimeException exception) {
            log.warn("清理 Token 黑名单失败：{}", exception.toString());
        }
    }
}
