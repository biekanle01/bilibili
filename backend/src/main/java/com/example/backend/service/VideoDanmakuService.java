package com.example.backend.service;

import com.baomidou.mybatisplus.spring.service.IService;
import com.example.backend.dto.CreateDanmakuRequest;
import com.example.backend.dto.DanmakuQuery;
import com.example.backend.dto.ReportDanmakuRequest;
import com.example.backend.entity.VideoDanmaku;
import com.example.backend.vo.DanmakuSegmentVO;
import com.example.backend.vo.DanmakuVO;

/**
 * <p>
 * 视频弹幕表 服务类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
public interface VideoDanmakuService extends IService<VideoDanmaku> {

    /**
     * 查询指定时间窗口内的可见弹幕。
     *
     * @param viewerId 当前访问者 ID，匿名访问传 null；用于过滤访问者已屏蔽用户的弹幕
     */
    DanmakuSegmentVO pageDanmaku(long videoId, DanmakuQuery query, Long viewerId);

    /**
     * 发送弹幕。
     */
    DanmakuVO createDanmaku(long videoId, long userId, CreateDanmakuRequest request);

    /**
     * 删除本人弹幕（逻辑删除）。
     */
    void deleteDanmaku(long danmakuId, long userId);

    /**
     * 举报弹幕，同一用户对同一弹幕只能举报一次。
     */
    void reportDanmaku(long danmakuId, long reporterUserId, ReportDanmakuRequest request);
}
