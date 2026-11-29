package com.example.backend.realtime;

import com.example.backend.vo.NotificationVO;

/**
 * 通知实时事件：在通知事务提交后触发 SSE 推送。
 *
 * @param recipientId 通知接收者
 * @param notification 新通知，未读数量变化时为 null
 * @param unreadCount 最新未读数量，为空时不推送
 */
public record NotificationRealtimeEvent(long recipientId, NotificationVO notification, Long unreadCount) {
}
