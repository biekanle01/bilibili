package com.example.backend.scheduler;

import com.example.backend.service.VideoUploadTaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UploadTaskCleanupSchedulerTest {

    private VideoUploadTaskService uploadTaskService;
    private UploadTaskCleanupScheduler scheduler;

    @BeforeEach
    void setUp() {
        uploadTaskService = mock(VideoUploadTaskService.class);
        scheduler = new UploadTaskCleanupScheduler(uploadTaskService);
    }

    @Test
    void cleanupShouldDelegateToExistingService() {
        when(uploadTaskService.cleanupExpiredTasks()).thenReturn(2);

        scheduler.cleanupExpiredTasks();

        verify(uploadTaskService).cleanupExpiredTasks();
    }

    @Test
    void cleanupFailureShouldNotEscapeScheduler() {
        when(uploadTaskService.cleanupExpiredTasks()).thenThrow(new RuntimeException("storage down"));

        assertThatCode(() -> scheduler.cleanupExpiredTasks()).doesNotThrowAnyException();
        verify(uploadTaskService).cleanupExpiredTasks();
    }

    @Test
    void scheduleShouldBeConfigurableThroughProperties() throws NoSuchMethodException {
        Method method = UploadTaskCleanupScheduler.class.getMethod("cleanupExpiredTasks");
        Scheduled scheduled = method.getAnnotation(Scheduled.class);

        assertThat(scheduled).isNotNull();
        assertThat(scheduled.fixedDelayString()).contains("app.upload.cleanup-interval-ms");
        assertThat(scheduled.initialDelayString()).contains("app.upload.cleanup-initial-delay-ms");
    }
}
