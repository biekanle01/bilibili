package com.example.backend.realtime;

import com.example.backend.vo.NotificationVO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class NotificationSseListenerTest {

    private final NotificationSseService sseService = mock(NotificationSseService.class);
    private final NotificationSseListener listener = new NotificationSseListener(sseService);

    @Test
    void onRealtimeEvent_shouldPushNotificationAndUnreadCount() {
        NotificationVO notification = notification();

        listener.onRealtimeEvent(new NotificationRealtimeEvent(2L, notification, 3L));

        verify(sseService).sendNotification(2L, notification);
        verify(sseService).sendUnreadCount(2L, 3L);
    }

    @Test
    void onRealtimeEvent_shouldOnlyPushUnreadCountWhenNotificationMissing() {
        listener.onRealtimeEvent(new NotificationRealtimeEvent(2L, null, 0L));

        verify(sseService).sendUnreadCount(2L, 0L);
        verify(sseService, never()).sendNotification(2L, null);
    }

    @Test
    void onRealtimeEvent_shouldSwallowPushFailure() {
        NotificationVO notification = notification();
        doThrow(new IllegalStateException("推送失败"))
                .when(sseService).sendNotification(2L, notification);

        assertDoesNotThrow(() -> listener.onRealtimeEvent(
                new NotificationRealtimeEvent(2L, notification, 3L)));
    }

    private NotificationVO notification() {
        return new NotificationVO("9", "VIDEO_LIKE", "VIDEO", "10", "10",
                "1", "爱丽丝", null, null, false, LocalDateTime.of(2026, 11, 29, 10, 0));
    }
}
