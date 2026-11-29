package com.example.backend.service.impl;

import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.vo.AdminAccountVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAdministratorServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Test
    void listAdministrators_shouldOnlyExposePublicFields() {
        when(userMapper.selectAdministrators(AdminAdministratorServiceImpl.ADMIN_LIST_LIMIT))
                .thenReturn(List.of(admin(1L, "root", "SUPER_ADMIN", "超级管理员"),
                        admin(2L, "ops", "ADMIN", "运营")));

        List<AdminAccountVO> result = new AdminAdministratorServiceImpl(userMapper).listAdministrators();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).id()).isEqualTo("1");
        assertThat(result.get(0).username()).isEqualTo("root");
        assertThat(result.get(0).role()).isEqualTo("SUPER_ADMIN");
        assertThat(result.get(1).role()).isEqualTo("ADMIN");
        verify(userMapper).selectAdministrators(AdminAdministratorServiceImpl.ADMIN_LIST_LIMIT);
    }

    private User admin(long id, String username, String role, String nickname) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setNickname(nickname);
        user.setRole(role);
        user.setCreatedAt(LocalDateTime.of(2026, 11, 1, 8, 0));
        return user;
    }
}
