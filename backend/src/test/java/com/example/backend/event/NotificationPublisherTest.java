package com.example.backend.event;

import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class NotificationPublisherTest {

    private final NotificationService notificationService = mock(NotificationService.class);
    private final NotificationPublisher publisher = new NotificationPublisher(notificationService);

    @Test
    void publish_shouldCreateImmediatelyWithoutTransaction() {
        NotificationCreateEvent event = event();

        publisher.publishAfterCommit(event);

        verify(notificationService).createNotification(event);
    }

    @Test
    void publish_shouldCreateAfterCommit() {
        NotificationCreateEvent event = event();

        newTransactionTemplate().executeWithoutResult(status -> publisher.publishAfterCommit(event));

        verify(notificationService).createNotification(event);
    }

    @Test
    void publish_shouldNotCreateWhenTransactionRollsBack() {
        NotificationCreateEvent event = event();

        newTransactionTemplate().executeWithoutResult(status -> {
            publisher.publishAfterCommit(event);
            status.setRollbackOnly();
        });

        verify(notificationService, never()).createNotification(any());
    }

    @Test
    void publish_shouldNotPropagateNotificationFailure() {
        NotificationCreateEvent event = event();
        doThrow(new IllegalStateException("数据库异常"))
                .when(notificationService).createNotification(event);

        assertDoesNotThrow(() -> publisher.publishAfterCommit(event));
    }

    private TransactionTemplate newTransactionTemplate() {
        return new TransactionTemplate(new FakeTransactionManager());
    }

    private NotificationCreateEvent event() {
        return new NotificationCreateEvent(
                2L, 1L, NotificationType.VIDEO_LIKE, NotificationTargetType.VIDEO, 10L, null, null);
    }

    /**
     * 仅驱动事务同步回调的测试事务管理器，不连接真实数据库。
     */
    private static class FakeTransactionManager implements PlatformTransactionManager {

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            TransactionSynchronizationManager.initSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(true);
            return new SimpleTransactionStatus(true);
        }

        @Override
        public void commit(TransactionStatus status) {
            if (status.isRollbackOnly()) {
                rollback(status);
                return;
            }
            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();
            try {
                synchronizations.forEach(TransactionSynchronization::afterCommit);
            } finally {
                synchronizations.forEach(synchronization ->
                        synchronization.afterCompletion(TransactionSynchronization.STATUS_COMMITTED));
                cleanup();
            }
        }

        @Override
        public void rollback(TransactionStatus status) {
            List<TransactionSynchronization> synchronizations =
                    TransactionSynchronizationManager.getSynchronizations();
            synchronizations.forEach(synchronization ->
                    synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            cleanup();
        }

        private void cleanup() {
            TransactionSynchronizationManager.clearSynchronization();
            TransactionSynchronizationManager.setActualTransactionActive(false);
        }
    }
}
