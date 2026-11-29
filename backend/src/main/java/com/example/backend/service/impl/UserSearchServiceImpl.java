package com.example.backend.service.impl;

import com.example.backend.common.ProfileValidation;
import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.UserSearchService;
import com.example.backend.vo.MentionUserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 用户搜索实现：昵称规范化后模糊匹配，返回公开字段。
 */
@Service
@RequiredArgsConstructor
public class UserSearchServiceImpl implements UserSearchService {

    private static final int MAX_LIMIT = 20;
    private static final int DEFAULT_LIMIT = 10;

    private final UserMapper userMapper;

    @Override
    public List<MentionUserVO> searchByNickname(String keyword, int limit) {
        if (keyword == null || keyword.isBlank()) {
            return List.of();
        }
        String normalized = ProfileValidation.normalize(keyword)
                .replace("%", "")
                .replace("_", "");
        if (normalized.isEmpty()) {
            return List.of();
        }
        int safeLimit = Math.min(Math.max(limit <= 0 ? DEFAULT_LIMIT : limit, 1), MAX_LIMIT);
        return userMapper.searchByNickname(normalized, safeLimit).stream()
                .map(this::toVO)
                .toList();
    }

    private MentionUserVO toVO(User user) {
        return new MentionUserVO(
                String.valueOf(user.getId()),
                user.getNickname(),
                user.getAvatarUrl());
    }
}
