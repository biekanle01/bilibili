package com.example.backend.storage.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.MinioProperties;
import com.example.backend.storage.StorageService;
import com.example.backend.storage.StoredObject;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.SetBucketPolicyArgs;
import io.minio.StatObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;
import io.minio.errors.ServerException;
import io.minio.http.Method;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 基于 MinIO 的存储实现，统一封装超时重试与错误映射。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MinioStorageService implements StorageService {

    private static final Set<String> ALLOWED_CONTENT_TYPES =
            Set.of("video/mp4", "image/jpeg", "image/png", "image/webp");

    private static final long MAX_FILE_SIZE = 500L * 1024 * 1024;

    private static final String READ_ONLY_POLICY = """
            {
              "Version": "2012-10-17",
              "Statement": [
                {
                  "Effect": "Allow",
                  "Principal": {"AWS": ["*"]},
                  "Action": ["s3:GetObject"],
                  "Resource": ["arn:aws:s3:::%s/*"]
                }
              ]
            }
            """;

    private final MinioClient minioClient;

    private final MinioProperties properties;

    @Override
    public void ensureReady() {
        String bucket = properties.getBucket();
        execute("ensure-bucket", bucket, () -> {
            boolean bucketExists = minioClient.bucketExists(
                    BucketExistsArgs.builder().bucket(bucket).build());
            if (!bucketExists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
            }
            return null;
        });
        execute("set-bucket-policy", bucket, () -> {
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder()
                    .bucket(bucket)
                    .config(READ_ONLY_POLICY.formatted(bucket))
                    .build());
            return null;
        });
    }

    @Override
    public StoredObject upload(Path file, String objectKey, String contentType, boolean overwrite) {
        String normalizedContentType = normalizeContentType(contentType);
        long size = validateFile(file);
        if (!overwrite && exists(objectKey)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "对象已存在：" + objectKey);
        }

        execute("upload", objectKey, () -> {
            try (InputStream input = Files.newInputStream(file)) {
                minioClient.putObject(PutObjectArgs.builder()
                        .bucket(properties.getBucket())
                        .object(objectKey)
                        .stream(input, size, -1)
                        .contentType(normalizedContentType)
                        .build());
            }
            return null;
        });
        return new StoredObject(objectKey, publicUrl(objectKey), size, normalizedContentType);
    }

    @Override
    public InputStream download(String objectKey) {
        return execute("download", objectKey, () -> {
            try {
                return minioClient.getObject(GetObjectArgs.builder()
                        .bucket(properties.getBucket())
                        .object(objectKey)
                        .build());
            } catch (ErrorResponseException exception) {
                if (isNotFound(exception)) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "对象不存在：" + objectKey);
                }
                throw exception;
            }
        });
    }

    @Override
    public void delete(String objectKey) {
        execute("delete", objectKey, () -> {
            minioClient.removeObject(RemoveObjectArgs.builder()
                    .bucket(properties.getBucket())
                    .object(objectKey)
                    .build());
            return null;
        });
    }

    @Override
    public boolean exists(String objectKey) {
        return execute("exists", objectKey, () -> {
            try {
                minioClient.statObject(StatObjectArgs.builder()
                        .bucket(properties.getBucket())
                        .object(objectKey)
                        .build());
                return true;
            } catch (ErrorResponseException exception) {
                if (isNotFound(exception)) {
                    return false;
                }
                throw exception;
            }
        });
    }

    @Override
    public String publicUrl(String objectKey) {
        String baseUrl = properties.getPublicBaseUrl();
        String normalizedBaseUrl = baseUrl.endsWith("/")
                ? baseUrl.substring(0, baseUrl.length() - 1)
                : baseUrl;
        return normalizedBaseUrl + "/" + properties.getBucket() + "/" + objectKey;
    }

    @Override
    public String presignedPutUrl(String objectKey, String contentType, int expireSeconds) {
        normalizeContentType(contentType);
        if (expireSeconds <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "预签名有效期必须大于 0 秒");
        }
        return execute("presign-put", objectKey, () -> minioClient.getPresignedObjectUrl(
                GetPresignedObjectUrlArgs.builder()
                        .method(Method.PUT)
                        .bucket(properties.getBucket())
                        .object(objectKey)
                        .expiry(expireSeconds, TimeUnit.SECONDS)
                        .build()));
    }

    @Override
    public StoredObject stat(String objectKey) {
        return execute("stat", objectKey, () -> {
            try {
                var response = minioClient.statObject(StatObjectArgs.builder()
                        .bucket(properties.getBucket())
                        .object(objectKey)
                        .build());
                return new StoredObject(objectKey, publicUrl(objectKey),
                        response.size(), response.contentType());
            } catch (ErrorResponseException exception) {
                if (isNotFound(exception)) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "对象不存在：" + objectKey);
                }
                throw exception;
            }
        });
    }

    private String normalizeContentType(String contentType) {
        if (!StringUtils.hasText(contentType)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "内容类型不能为空");
        }
        String normalized = contentType.toLowerCase(Locale.ROOT);
        if (!ALLOWED_CONTENT_TYPES.contains(normalized)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "不支持的内容类型：" + contentType);
        }
        return normalized;
    }

    private long validateFile(Path file) {
        if (file == null || !Files.isRegularFile(file) || !Files.isReadable(file)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "文件不存在或不可读：" + file);
        }
        long size;
        try {
            size = Files.size(file);
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "无法读取文件大小：" + file);
        }
        if (size <= 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "文件内容为空：" + file);
        }
        if (size > MAX_FILE_SIZE) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "文件超过 500 MB 限制：" + file);
        }
        return size;
    }

    private <T> T execute(String operation, String objectKey, StorageAction<T> action) {
        int maxAttempts = Math.max(1, properties.getMaxAttempts());
        for (int attempt = 1; attempt <= maxAttempts; attempt += 1) {
            try {
                return action.run();
            } catch (BusinessException exception) {
                throw exception;
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw storageFailure(operation, objectKey, attempt, exception);
            } catch (Exception exception) {
                if (attempt >= maxAttempts || !isRetryable(exception)) {
                    throw storageFailure(operation, objectKey, attempt, exception);
                }
                log.warn("MinIO {} 失败，准备重试：objectKey={}, attempt={}/{}, reason={}",
                        operation, objectKey, attempt, maxAttempts, exception.toString());
                if (!sleep(backoffMillis(attempt))) {
                    throw storageFailure(operation, objectKey, attempt, exception);
                }
            }
        }
        throw new IllegalStateException("重试流程异常终止");
    }

    private boolean isRetryable(Exception exception) {
        if (exception instanceof ErrorResponseException responseException) {
            int status = responseException.response() == null ? 0 : responseException.response().code();
            return status >= 500 || status == 429;
        }
        if (exception instanceof ServerException) {
            return true;
        }
        if (exception instanceof IOException) {
            return true;
        }
        if (exception instanceof MinioException) {
            return exception.getCause() instanceof IOException;
        }
        return false;
    }

    private boolean isNotFound(ErrorResponseException exception) {
        if (exception.response() != null && exception.response().code() == 404) {
            return true;
        }
        if (exception.errorResponse() == null) {
            return false;
        }
        String code = exception.errorResponse().code();
        return "NoSuchKey".equals(code) || "NoSuchObject".equals(code);
    }

    private BusinessException storageFailure(String operation, String objectKey, int attempts, Exception cause) {
        log.error("MinIO {} 最终失败：objectKey={}, attempts={}", operation, objectKey, attempts, cause);
        return new BusinessException(ErrorCode.INTERNAL_ERROR, "对象存储操作失败，请稍后重试");
    }

    private long backoffMillis(int attempt) {
        return attempt == 1 ? 200L : 500L;
    }

    private boolean sleep(long millis) {
        try {
            Thread.sleep(millis);
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @FunctionalInterface
    private interface StorageAction<T> {
        T run() throws Exception;
    }
}
