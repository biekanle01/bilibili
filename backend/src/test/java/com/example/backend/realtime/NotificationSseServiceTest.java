package com.example.backend.realtime;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.NotificationSseProperties;
import com.example.backend.vo.NotificationVO;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationSseServiceTest {

    @Test
    void subscribe_shouldAllowMultipleConnectionsAndRejectOverLimit() {
        NotificationSseService service = serviceWithLimit(2);
        try {
            assertThat(service.subscribe(7L)).isInstanceOf(SseEmitter.class);
            assertThat(service.subscribe(7L)).isInstanceOf(SseEmitter.class);

            assertThatThrownBy(() -> service.subscribe(7L))
                    .isInstanceOf(BusinessException.class)
                    .extracting(exception -> ((BusinessException) exception).getErrorCode())
                    .isEqualTo(ErrorCode.TOO_MANY_REQUESTS);

            assertThatNoException().isThrownBy(() -> service.subscribe(8L));
        } finally {
            service.shutdown();
        }
    }

    @Test
    void send_shouldIgnoreOfflineUserWithoutFailing() {
        NotificationSseService service = serviceWithLimit(2);
        try {
            assertThatNoException().isThrownBy(() -> {
                service.sendNotification(99L, notification());
                service.sendUnreadCount(99L, 5L);
                service.sendNotification(99L, null);
            });
        } finally {
            service.shutdown();
        }
    }

    private NotificationSseService serviceWithLimit(int limit) {
        NotificationSseProperties properties = new NotificationSseProperties();
        properties.setMaxConnectionsPerUser(limit);
        return new NotificationSseService(properties, new com.fasterxml.jackson.databind.ObjectMapper());
    }

    private NotificationVO notification() {
        return new NotificationVO("9", "VIDEO_LIKE", "VIDEO", "10", "10",
                "1", "爱丽丝", null, null, false, LocalDateTime.of(2026, 11, 29, 10, 0));
    }
}
