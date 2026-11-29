package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 用户数据访问。
 */
public interface UserMapper extends BaseMapper<User> {

    /**
     * 资料条件更新（乐观锁）：昵称与简介仅当版本一致且未删除时生效。
     */
    @Update("""
            UPDATE app_user
            SET nickname = #{nickname},
                nickname_normalized = #{nicknameNormalized},
                bio = #{bio},
                version = version + 1
            WHERE id = #{id}
              AND version = #{version}
              AND is_deleted = 0
            """)
    int updateProfile(@Param("id") long id,
                      @Param("nickname") String nickname,
                      @Param("nicknameNormalized") String nicknameNormalized,
                      @Param("bio") String bio,
                      @Param("version") int version);

    /**
     * 头像条件更新（乐观锁）：仅当版本一致且未删除时生效。
     */
    @Update("""
            UPDATE app_user
            SET avatar_url = #{avatarUrl},
                version = version + 1
            WHERE id = #{id}
              AND version = #{version}
              AND is_deleted = 0
            """)
    int updateAvatar(@Param("id") long id,
                     @Param("avatarUrl") String avatarUrl,
                     @Param("version") int version);

    /**
     * 修改密码哈希并递增版本号；仅对未删除用户生效。
     */
    @Update("""
            UPDATE app_user
            SET password_hash = #{passwordHash},
                version = version + 1
            WHERE id = #{id}
              AND is_deleted = 0
            """)
    int updatePassword(@Param("id") long id, @Param("passwordHash") String passwordHash);

    /**
     * 数据修复专用：同步更新昵称展示值与规范化值（仅用于 NFKC 兼容回填）。
     */
    @Update("""
            UPDATE app_user
            SET nickname = #{nickname},
                nickname_normalized = #{nicknameNormalized}
            WHERE id = #{id}
            """)
    int updateNicknameForMigration(@Param("id") long id,
                                   @Param("nickname") String nickname,
                                   @Param("nicknameNormalized") String nicknameNormalized);

    /**
     * 按规范化昵称模糊搜索未删除用户，仅返回公开字段；完全匹配优先。
     */
    @Select("""
            SELECT id, nickname, avatar_url
            FROM app_user
            WHERE is_deleted = 0
              AND nickname_normalized LIKE CONCAT('%', #{keyword}, '%')
            ORDER BY CASE WHEN nickname_normalized = #{keyword} THEN 0 ELSE 1 END,
                     nickname_normalized ASC,
                     id ASC
            LIMIT #{limit}
            """)
    List<User> searchByNickname(@Param("keyword") String keyword, @Param("limit") int limit);

    /**
     * 查询全部管理员账号（ADMIN / SUPER_ADMIN），仅返回公开字段。
     */
    @Select("""
            SELECT id, username, nickname, role, created_at
            FROM app_user
            WHERE is_deleted = 0
              AND role IN ('ADMIN', 'SUPER_ADMIN')
            ORDER BY CASE WHEN role = 'SUPER_ADMIN' THEN 0 ELSE 1 END,
                     created_at ASC,
                     id ASC
            LIMIT #{limit}
            """)
    List<User> selectAdministrators(@Param("limit") int limit);
}
