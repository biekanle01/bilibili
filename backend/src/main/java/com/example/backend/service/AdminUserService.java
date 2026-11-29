package com.example.backend.service;

import com.example.backend.dto.AdminUserQuery;
import com.example.backend.dto.BanUserRequest;
import com.example.backend.dto.UnbanUserRequest;
import com.example.backend.vo.AdminUserDetailVO;
import com.example.backend.vo.AdminUserListVO;
import com.example.backend.vo.AdminUserOperationVO;
import com.example.backend.vo.PageResult;

/**
 * 管理员用户管理服务：用户查询、详情、封禁与解封。
 */
public interface AdminUserService {

    /**
     * 分页查询全站用户，支持 UID/昵称搜索、状态筛选与注册时间排序。
     */
    PageResult<AdminUserListVO> pageUsers(AdminUserQuery query);

    /**
     * 查询用户详情，不存在时返回 404。
     */
    AdminUserDetailVO getUserDetail(long userId);

    /**
     * 封禁用户：写入账号状态并记录操作，不删除用户任何内容数据。
     *
     * @param adminUserId 当前登录管理员 ID，来自 JWT，不接受前端传入
     */
    AdminUserDetailVO banUser(long userId, long adminUserId, BanUserRequest request);

    /**
     * 解封用户：恢复账号状态并记录操作。
     *
     * @param adminUserId 当前登录管理员 ID，来自 JWT，不接受前端传入
     */
    AdminUserDetailVO unbanUser(long userId, long adminUserId, UnbanUserRequest request);

    /**
     * 分页查询指定用户的封禁/解封操作记录。
     */
    PageResult<AdminUserOperationVO> pageOperations(long userId, int page, int size);
}
