package com.example.backend.processing;

/**
 * 视频处理业务：下载原始对象、探测、转码、封面、上传并更新状态。
 */
public interface VideoProcessingService {

    /**
     * 处理指定视频；仅处理处于 PROCESSING 状态的视频，失败时记录原因。
     */
    void process(long videoId);
}
