package com.example.backend.service;

import com.example.backend.vo.CoverUploadVO;
import com.example.backend.vo.VideoManagementVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 视频封面：投稿前上传草稿封面、已投稿视频替换封面、从视频帧截取封面。
 */
public interface VideoCoverService {

    /**
     * 投稿前上传自定义封面，返回可写入发布请求的封面地址。
     */
    CoverUploadVO uploadDraftCover(long userId, MultipartFile file);

    /**
     * 替换自己投稿视频的封面，仅投稿者本人可操作。
     */
    VideoManagementVO replaceCover(long userId, long videoId, MultipartFile file);

    /**
     * 从视频指定时间点截取画面作为封面，仅投稿者本人可操作。
     */
    VideoManagementVO extractFrameCover(long userId, long videoId, int timeSec);
}
