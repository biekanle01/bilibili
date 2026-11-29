package com.example.backend.service;

import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.vo.NotificationVO;
import com.example.backend.vo.PageResult;

/**
 * 站内通知业务：创建、分页查询、未读统计与已读标记。
 */
public interface NotificationService {

    /**
     * 创建通知；接收者与触发者相同时不创建。
     *
     * @return 已持久化的通知展示信息；未创建时返回 null
     */
    NotificationVO createNotification(NotificationCreateEvent event);

    /**
     * 分页查询指定接收者的通知。
     */
    PageResult<NotificationVO> pageNotifications(long recipientId, int page, int size);

    /**
     * 统计指定接收者的未读通知数量。
     */
    long countUnread(long recipientId);

    /**
     * 将指定通知标记为已读，仅允许通知接收者操作。
     */
    void markRead(long notificationId, long recipientId);

    /**
     * 将接收者的全部未读通知标记为已读。
     */
    void markAllRead(long recipientId);
}
