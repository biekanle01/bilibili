package com.example.backend.storage.impl;

import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.config.MinioProperties;
import com.example.backend.storage.StoredObject;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.MinioClient;
import io.minio.ObjectWriteResponse;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.errors.ErrorResponseException;
import okhttp3.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MinioStorageServiceTest {

    @Mock
    private MinioClient minioClient;

    @TempDir
    private Path tempDir;

    private MinioStorageService storageService;

    private Path videoFile;

    @BeforeEach
    void setUp() throws IOException {
        MinioProperties properties = new MinioProperties();
        properties.setEndpoint("http://localhost:9000");
        properties.setAccessKey("bilibili");
        properties.setSecretKey("bilibili123456");
        properties.setBucket("bilibili-media");
        properties.setPublicBaseUrl("http://localhost:9000/");
        properties.setMaxAttempts(3);
        storageService = new MinioStorageService(minioClient, properties);

        videoFile = tempDir.resolve("1.mp4");
        Files.write(videoFile, new byte[]{1, 2, 3, 4});
    }

    @Test
    void upload_shouldPutObjectAndReturnPublicUrl() throws Exception {
        when(minioClient.putObject(any(PutObjectArgs.class)))
                .thenReturn(mock(ObjectWriteResponse.class));

        StoredObject result = storageService.upload(videoFile, "videos/1.mp4", "video/mp4", true);

        assertThat(result.objectKey()).isEqualTo("videos/1.mp4");
        assertThat(result.publicUrl())
                .isEqualTo("http://localhost:9000/bilibili-media/videos/1.mp4");
        assertThat(result.size()).isEqualTo(4);
        assertThat(result.contentType()).isEqualTo("video/mp4");
        verify(minioClient).putObject(any(PutObjectArgs.class));
    }

    @Test
    void upload_shouldRetryTransientFailureThenSucceed() throws Exception {
        when(minioClient.putObject(any(PutObjectArgs.class)))
                .thenThrow(new IOException("connection reset"))
                .thenReturn(mock(ObjectWriteResponse.class));

        storageService.upload(videoFile, "videos/1.mp4", "video/mp4", true);

        verify(minioClient, times(2)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void upload_shouldFailAfterRetriesExhausted() throws Exception {
        when(minioClient.putObject(any(PutObjectArgs.class)))
                .thenThrow(new IOException("timeout"));

        BusinessException exception = catchThrowableOfType(
                () -> storageService.upload(videoFile, "videos/1.mp4", "video/mp4", true),
                BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR);
        verify(minioClient, times(3)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void upload_shouldNotRetryPermissionError() throws Exception {
        ErrorResponseException permissionError = httpError(403);
        when(minioClient.putObject(any(PutObjectArgs.class))).thenThrow(permissionError);

        BusinessException exception = catchThrowableOfType(
                () -> storageService.upload(videoFile, "videos/1.mp4", "video/mp4", true),
                BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR);
        verify(minioClient, times(1)).putObject(any(PutObjectArgs.class));
    }

    @Test
    void upload_shouldRejectMissingFile() {
        BusinessException exception = catchThrowableOfType(
                () -> storageService.upload(
                        tempDir.resolve("missing.mp4"), "videos/9.mp4", "video/mp4", true),
                BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void upload_shouldRejectUnsupportedContentType() {
        BusinessException exception = catchThrowableOfType(
                () -> storageService.upload(videoFile, "videos/1.mp4", "text/plain", true),
                BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.BAD_REQUEST);
    }

    @Test
    void exists_shouldReturnTrueWhenStatSucceeds() throws Exception {
        when(minioClient.statObject(any(StatObjectArgs.class)))
                .thenReturn(mock(StatObjectResponse.class));

        assertThat(storageService.exists("videos/1.mp4")).isTrue();
    }

    @Test
    void exists_shouldReturnFalseWhenObjectMissing() throws Exception {
        ErrorResponseException notFound = httpError(404);
        when(minioClient.statObject(any(StatObjectArgs.class))).thenThrow(notFound);

        assertThat(storageService.exists("videos/1.mp4")).isFalse();
    }

    @Test
    void exists_shouldThrowOnNetworkErrorInsteadOfReturningFalse() throws Exception {
        when(minioClient.statObject(any(StatObjectArgs.class)))
                .thenThrow(new IOException("timeout"));

        BusinessException exception = catchThrowableOfType(
                () -> storageService.exists("videos/1.mp4"), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    @Test
    void delete_shouldRemoveObject() throws Exception {
        doNothing().when(minioClient).removeObject(any(RemoveObjectArgs.class));

        storageService.delete("videos/1.mp4");

        verify(minioClient).removeObject(any(RemoveObjectArgs.class));
    }

    @Test
    void download_shouldReturnStream() throws Exception {
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenReturn(response);

        assertThat(storageService.download("videos/1.mp4")).isSameAs(response);
    }

    @Test
    void download_shouldMapMissingObjectToNotFound() throws Exception {
        ErrorResponseException notFound = httpError(404);
        when(minioClient.getObject(any(GetObjectArgs.class))).thenThrow(notFound);

        BusinessException exception = catchThrowableOfType(
                () -> storageService.download("videos/1.mp4"), BusinessException.class);

        assertThat(exception).isNotNull();
        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.NOT_FOUND);
    }

    private ErrorResponseException httpError(int status) {
        ErrorResponseException exception = mock(ErrorResponseException.class);
        Response response = mock(Response.class);
        when(response.code()).thenReturn(status);
        when(exception.response()).thenReturn(response);
        return exception;
    }
}
