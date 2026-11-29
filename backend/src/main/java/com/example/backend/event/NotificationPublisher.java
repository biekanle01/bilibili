package com.example.backend.event;

import com.example.backend.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 在原业务事务提交后创建通知，避免原业务回滚后残留通知。
 * 通知属于附属业务，创建失败只记录错误日志，不影响点赞、评论、关注等主流程。
 */
@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private static final Logger log = LoggerFactory.getLogger(NotificationPublisher.class);

    private final NotificationService notificationService;

    public void publishAfterCommit(NotificationCreateEvent event) {
        if (event == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    createNotification(event);
                }
            });
            return;
        }
        createNotification(event);
    }

    private void createNotification(NotificationCreateEvent event) {
        try {
            notificationService.createNotification(event);
        } catch (RuntimeException exception) {
            log.error("创建站内通知失败 recipientId={}, senderId={}, type={}, targetType={}, targetId={}",
                    event.recipientId(), event.senderId(), event.type(),
                    event.targetType(), event.targetId(), exception);
        }
    }
}
