package com.example.backend.service;

import com.example.backend.vo.VideoQualityVO;

import java.util.List;

/**
 * 视频清晰度版本查询与清理。
 */
public interface VideoQualityService {

    /**
     * 查询视频已成功生成且可播放的清晰度版本，按清晰度从高到低排序。
     */
    List<VideoQualityVO> listAvailable(long videoId);

    /**
     * 删除视频全部清晰度记录及其存储文件，仅清理属于该视频的对象。
     */
    void deleteForVideo(long videoId);
}
