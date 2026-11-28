package com.example.backend.storage;

import java.io.InputStream;
import java.nio.file.Path;

/**
 * 对象存储能力：上传、下载、删除、存在性校验与公开地址生成。
 */
public interface StorageService {

    /**
     * 确保存储桶存在，并设置匿名只读策略。
     */
    void ensureReady();

    /**
     * 上传本地文件。
     *
     * @param file        本地文件
     * @param objectKey   对象键
     * @param contentType 内容类型
     * @param overwrite   是否覆盖已存在对象
     */
    StoredObject upload(Path file, String objectKey, String contentType, boolean overwrite);

    /**
     * 下载对象，返回的流由调用方关闭。
     */
    InputStream download(String objectKey);

    /**
     * 删除对象；对象不存在时视为成功。
     */
    void delete(String objectKey);

    /**
     * 判断对象是否存在；网络或服务异常时抛出异常，不返回 false。
     */
    boolean exists(String objectKey);

    /**
     * 生成公开访问地址。
     */
    String publicUrl(String objectKey);
}
