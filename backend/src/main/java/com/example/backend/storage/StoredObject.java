package com.example.backend.storage;

/**
 * 上传完成后的对象信息。
 */
public record StoredObject(String objectKey, String publicUrl, long size, String contentType) {
}
