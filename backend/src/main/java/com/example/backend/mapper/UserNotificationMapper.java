package com.example.backend.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.dto.NotificationRow;
import com.example.backend.entity.UserNotification;
import org.apache.ibatis.annotations.Param;

/**
 * 站内通知 Mapper。
 */
public interface UserNotificationMapper extends BaseMapper<UserNotification> {

    /**
     * 分页查询接收者的通知，附带触发用户公开资料。
     */
    Page<NotificationRow> selectPageByRecipient(Page<NotificationRow> page,
                                                @Param("recipientId") long recipientId);

    /**
     * 按 ID 查询通知并附带触发用户公开资料。
     */
    NotificationRow selectRowById(@Param("id") long id);

    /**
     * 统计接收者未读通知数量。
     */
    long countUnread(@Param("recipientId") long recipientId);

    /**
     * 将接收者的指定通知标记为已读，非本人或已读时返回 0。
     */
    int markRead(@Param("id") long id, @Param("recipientId") long recipientId);

    /**
     * 将接收者的全部未读通知标记为已读。
     */
    int markAllRead(@Param("recipientId") long recipientId);
}
