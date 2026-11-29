package com.example.backend.service;

import com.example.backend.vo.AdminAccountVO;

import java.util.List;

/**
 * 管理员账号只读查询，权限由 Spring Security 限定为超级管理员。
 */
public interface AdminAdministratorService {

    /**
     * 查询全部管理员账号，仅返回公开字段。
     */
    List<AdminAccountVO> listAdministrators();
}
