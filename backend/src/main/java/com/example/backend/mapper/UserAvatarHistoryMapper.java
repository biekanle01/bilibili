package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.backend.entity.UserAvatarHistory;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 头像历史数据访问。
 */
public interface UserAvatarHistoryMapper extends BaseMapper<UserAvatarHistory> {

    /**
     * 清除用户全部“当前头像”标记。
     */
    @Update("UPDATE user_avatar_history SET is_current = 0 WHERE user_id = #{userId} AND is_current = 1")
    int clearCurrent(@Param("userId") long userId);

    /**
     * 将指定历史记录标记为当前头像（仅限本人且审核通过）。
     */
    @Update("""
            UPDATE user_avatar_history
            SET is_current = 1
            WHERE id = #{id}
              AND user_id = #{userId}
              AND review_status = 'APPROVED'
            """)
    int markCurrent(@Param("id") long id, @Param("userId") long userId);
}
