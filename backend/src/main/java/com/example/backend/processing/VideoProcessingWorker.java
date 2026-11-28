package com.example.backend.processing;

import com.example.backend.config.ProcessingProperties;
import com.example.backend.entity.Video;
import com.example.backend.mapper.VideoMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 后台处理任务调度：恢复中断任务、原子领取、限制并发并异步执行。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VideoProcessingWorker {

    private final VideoProcessingService processingService;

    private final VideoMapper videoMapper;

    private final ProcessingProperties properties;

    private final AtomicInteger inFlight = new AtomicInteger();

    private ExecutorService executor;

    @PostConstruct
    void init() {
        int concurrency = Math.max(1, properties.getMaxConcurrent());
        executor = Executors.newFixedThreadPool(concurrency, runnable -> {
            Thread thread = new Thread(runnable, "video-processing");
            thread.setDaemon(true);
            return thread;
        });
    }

    @Scheduled(fixedDelayString = "${app.processing.poll-interval-ms:5000}",
            initialDelayString = "${app.processing.poll-interval-ms:5000}")
    public void poll() {
        if (!properties.isEnabled()) {
            return;
        }
        try {
            int staleSeconds = Math.max(1, properties.getStaleTimeoutSeconds());
            videoMapper.resetStaleProcessing(LocalDateTime.now().minusSeconds(staleSeconds));

            int slots = properties.getMaxConcurrent() - inFlight.get();
            if (slots <= 0) {
                return;
            }
            LocalDateTime retryBefore = LocalDateTime.now()
                    .minusSeconds(Math.max(1, properties.getRetryDelaySeconds()));
            List<Video> tasks = videoMapper.selectProcessable(
                    properties.getMaxAttempts(), retryBefore, slots);
            for (Video task : tasks) {
                if (inFlight.get() >= properties.getMaxConcurrent()) {
                    break;
                }
                if (videoMapper.claimProcessing(task.getId(), properties.getMaxAttempts()) == 0) {
                    continue;
                }
                inFlight.incrementAndGet();
                executor.submit(() -> {
                    try {
                        processingService.process(task.getId());
                    } catch (RuntimeException exception) {
                        log.error("视频处理任务异常：videoId={}", task.getId(), exception);
                    } finally {
                        inFlight.decrementAndGet();
                    }
                });
            }
        } catch (RuntimeException exception) {
            log.error("轮询视频处理任务失败", exception);
        }
    }

    @PreDestroy
    void shutdown() {
        if (executor != null) {
            executor.shutdownNow();
        }
    }
}
