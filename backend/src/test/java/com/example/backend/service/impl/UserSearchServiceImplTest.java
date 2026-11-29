package com.example.backend.service.impl;

import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.vo.MentionUserVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserSearchServiceImplTest {

    private UserMapper userMapper;
    private UserSearchServiceImpl userSearchService;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        userSearchService = new UserSearchServiceImpl(userMapper);
    }

    @Test
    void blankKeyword_shouldReturnEmptyWithoutQuery() {
        assertThat(userSearchService.searchByNickname(" ", 10)).isEmpty();
        assertThat(userSearchService.searchByNickname(null, 10)).isEmpty();
        verify(userMapper, never()).searchByNickname(anyString(), anyInt());
    }

    @Test
    void search_shouldNormalizeKeywordAndMapPublicFields() {
        User user = new User();
        user.setId(2L);
        user.setNickname("鲍勃");
        user.setAvatarUrl("https://example.com/a.png");
        when(userMapper.searchByNickname("bob", 5)).thenReturn(List.of(user));

        List<MentionUserVO> result = userSearchService.searchByNickname("  BOB  ", 5);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).id()).isEqualTo("2");
        assertThat(result.get(0).nickname()).isEqualTo("鲍勃");
        assertThat(result.get(0).avatarUrl()).isEqualTo("https://example.com/a.png");
    }

    @Test
    void search_shouldStripLikeWildcards() {
        when(userMapper.searchByNickname("ab", 10)).thenReturn(List.of());

        userSearchService.searchByNickname("%a_b%", 10);

        verify(userMapper).searchByNickname("ab", 10);
    }

    @Test
    void search_shouldClampLimit() {
        when(userMapper.searchByNickname("abc", 20)).thenReturn(List.of());

        userSearchService.searchByNickname("abc", 100);

        verify(userMapper).searchByNickname("abc", 20);
    }
}
