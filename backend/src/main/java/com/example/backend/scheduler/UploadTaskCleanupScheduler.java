package com.example.backend.scheduler;

import com.example.backend.service.VideoUploadTaskService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定期清理过期且未发布的上传任务及其 MinIO 对象。
 * 间隔与首次延迟均可通过 app.upload.* 配置调整。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UploadTaskCleanupScheduler {

    private final VideoUploadTaskService videoUploadTaskService;

    @Scheduled(
            fixedDelayString = "${app.upload.cleanup-interval-ms:3600000}",
            initialDelayString = "${app.upload.cleanup-initial-delay-ms:60000}")
    public void cleanupExpiredTasks() {
        try {
            int cleaned = videoUploadTaskService.cleanupExpiredTasks();
            if (cleaned > 0) {
                log.info("过期上传任务自动清理完成：清理 {} 个任务", cleaned);
            }
        } catch (RuntimeException exception) {
            // 单次调度失败不终止后续调度，也不影响业务请求。
            log.warn("过期上传任务自动清理失败，将在下次调度重试", exception);
        }
    }
}
