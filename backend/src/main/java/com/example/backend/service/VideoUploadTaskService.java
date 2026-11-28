package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.dto.UploadCompleteRequest;
import com.example.backend.dto.UploadInitRequest;
import com.example.backend.entity.VideoUploadTask;
import com.example.backend.vo.UploadCompleteVO;
import com.example.backend.vo.UploadInitVO;

/**
 * <p>
 * 视频上传任务 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoUploadTaskService extends IService<VideoUploadTask> {

    /**
     * 校验文件信息并生成上传任务与预签名 PUT 地址。
     */
    UploadInitVO initUpload(long userId, UploadInitRequest request);

    /**
     * 确认对象已上传，校验后创建视频记录；重复调用幂等。
     */
    UploadCompleteVO completeUpload(long userId, UploadCompleteRequest request);

    /**
     * 取消上传任务，尽力清理未发布的临时对象；重复取消幂等。
     */
    void cancelUpload(long userId, String uploadId);

    /**
     * 清理已过期且未发布的上传任务及其对象，返回清理任务数。
     */
    int cleanupExpiredTasks();
}
