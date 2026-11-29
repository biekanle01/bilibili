package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.User;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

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
}
