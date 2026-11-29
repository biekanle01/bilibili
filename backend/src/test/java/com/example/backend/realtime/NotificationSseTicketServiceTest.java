package com.example.backend.realtime;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.NotificationSseProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationSseTicketServiceTest {

    private NotificationSseTicketService ticketService;

    @BeforeEach
    void setUp() {
        NotificationSseProperties properties = new NotificationSseProperties();
        properties.setTicketTtlSeconds(60);
        ticketService = new NotificationSseTicketService(properties);
    }

    @Test
    void consume_shouldReturnIssuedUser() {
        String ticket = ticketService.issue(7L);

        assertThat(ticketService.consume(ticket)).isEqualTo(7L);
    }

    @Test
    void consume_shouldRejectReusedTicket() {
        String ticket = ticketService.issue(7L);
        ticketService.consume(ticket);

        assertThatThrownBy(() -> ticketService.consume(ticket))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    void consume_shouldRejectUnknownOrBlankTicket() {
        assertThatThrownBy(() -> ticketService.consume("not-exist"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ticketService.consume(" "))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ticketService.consume(null))
                .isInstanceOf(BusinessException.class);
    }
}
