package com.example.backend.config;

import com.example.backend.common.ProfileValidation;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 昵称规范化兼容回填：把历史数据的 nickname_normalized 统一到当前 NFKC 规则。
 *
 * <p>历史迁移 V6 只做了 LOWER(TRIM)；本次规范化引入 NFKC 与码点上限。启动时幂等扫描，
 * 发现不一致则更新；若多个昵称规范化后冲突或超长，保留 id 最小者，其余改为 u{id}，
 * 不删除任何用户数据。可通过 app.profile.nickname-backfill-enabled 关闭。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.profile.nickname-backfill-enabled", havingValue = "true", matchIfMissing = true)
public class NicknameNormalizationBackfill implements ApplicationRunner {

    private final UserMapper userMapper;

    @Override
    public void run(ApplicationArguments args) {
        List<User> users;
        try {
            users = userMapper.selectList(null);
        } catch (RuntimeException exception) {
            log.warn("昵称规范化回填跳过：无法读取用户表（{}）", exception.toString());
            return;
        }
        Map<String, Long> claimed = new HashMap<>();
        int updated = 0;
        for (User user : users) {
            if (user.getNickname() == null) {
                continue;
            }
            String expected = ProfileValidation.normalize(user.getNickname());
            if (expected.isEmpty() || ProfileValidation.codePointLength(expected)
                    > ProfileValidation.MAX_NORMALIZED_CODE_POINTS || claimed.containsKey(expected)) {
                expected = "u" + user.getId();
                update(user, expected, "u" + user.getId());
                claimed.put(expected, user.getId());
                updated += 1;
                continue;
            }
            claimed.put(expected, user.getId());
            if (!expected.equals(user.getNicknameNormalized())) {
                update(user, user.getNickname(), expected);
                updated += 1;
            }
        }
        if (updated > 0) {
            log.info("昵称规范化回填完成：更新 {} 条", updated);
        }
    }

    private void update(User user, String nickname, String normalized) {
        try {
            userMapper.updateNicknameForMigration(user.getId(), nickname, normalized.toLowerCase(Locale.ROOT));
        } catch (RuntimeException exception) {
            log.warn("昵称规范化回填失败：userId={}, reason={}", user.getId(), exception.toString());
        }
    }
}
