package com.example.backend.service;

import com.example.backend.vo.MentionUserVO;

import java.util.List;

/**
 * 用户搜索：供评论 @ 用户选择器使用。
 */
public interface UserSearchService {

    /**
     * 按昵称模糊搜索用户，最多返回 limit 个结果。
     */
    List<MentionUserVO> searchByNickname(String keyword, int limit);
}
