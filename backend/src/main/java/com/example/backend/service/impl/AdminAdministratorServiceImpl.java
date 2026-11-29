package com.example.backend.service.impl;

import com.example.backend.entity.User;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.AdminAdministratorService;
import com.example.backend.vo.AdminAccountVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 管理员账号只读查询实现。
 */
@Service
@RequiredArgsConstructor
public class AdminAdministratorServiceImpl implements AdminAdministratorService {

    /** 管理员列表上限，避免一次返回过多账号。 */
    static final int ADMIN_LIST_LIMIT = 100;

    private final UserMapper userMapper;

    @Override
    public List<AdminAccountVO> listAdministrators() {
        return userMapper.selectAdministrators(ADMIN_LIST_LIMIT).stream()
                .map(this::toVO)
                .toList();
    }

    private AdminAccountVO toVO(User user) {
        return new AdminAccountVO(
                String.valueOf(user.getId()),
                user.getUsername(),
                user.getNickname(),
                user.getRole(),
                user.getCreatedAt());
    }
}
