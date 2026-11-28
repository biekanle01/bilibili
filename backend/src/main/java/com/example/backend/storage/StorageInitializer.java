package com.example.backend.storage;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 启动时检查存储桶；MinIO 不可用时不阻断应用启动。
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
public class StorageInitializer implements ApplicationRunner {

    private final StorageService storageService;

    @Override
    public void run(ApplicationArguments args) {
        try {
            storageService.ensureReady();
            log.info("MinIO 存储桶检查完成");
        } catch (RuntimeException exception) {
            log.warn("MinIO 初始化失败，存储能力暂不可用：{}", exception.getMessage());
        }
    }
}
