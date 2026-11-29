package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.DanmakuFontSize;
import com.example.backend.common.DanmakuStatus;
import com.example.backend.common.DanmakuType;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.SensitiveWordChecker;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.config.DanmakuProperties;
import com.example.backend.dto.CreateDanmakuRequest;
import com.example.backend.dto.DanmakuQuery;
import com.example.backend.dto.ReportDanmakuRequest;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoDanmaku;
import com.example.backend.entity.VideoDanmakuReport;
import com.example.backend.mapper.VideoDanmakuMapper;
import com.example.backend.mapper.VideoDanmakuReportMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.VideoDanmakuService;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.DanmakuSegmentVO;
import com.example.backend.vo.DanmakuVO;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * <p>
 * 视频弹幕表 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
@RequiredArgsConstructor
public class VideoDanmakuServiceImpl extends ServiceImpl<VideoDanmakuMapper, VideoDanmaku>
        implements VideoDanmakuService {

    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String DANMAKU_NOT_FOUND = "弹幕不存在或已删除";
    private static final String NO_PERMISSION = "无权删除该弹幕";
    private static final String DUPLICATE_CONTENT = "请勿重复发送相同弹幕";
    private static final Set<String> ALLOWED_COLORS = Set.of(
            "#FFFFFF", "#FF4D4F", "#FFA500", "#FFD700",
            "#52C41A", "#00CED1", "#4D9BFF", "#B37FEB");

    private final VideoDanmakuMapper danmakuMapper;
    private final VideoDanmakuReportMapper reportMapper;
    private final VideoMapper videoMapper;
    private final SensitiveWordChecker sensitiveWordChecker;
    private final DanmakuProperties properties;
    private final UserBlockService userBlockService;

    @Override
    public DanmakuSegmentVO pageDanmaku(long videoId, DanmakuQuery query, Long viewerId) {
        requirePlayableVideo(videoId);

        long fromMs = query.getFromMs() == null ? 0L : query.getFromMs();
        long toMs = query.getToMs() == null ? fromMs + properties.getDefaultQueryWindowMs() : query.getToMs();
        int limit = query.getLimit() == null ? properties.getMaxQueryLimit() : query.getLimit();

        if (fromMs < 0 || toMs <= fromMs) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "fromMs/toMs: 时间窗口不合法");
        }
        if (toMs - fromMs > properties.getMaxQueryWindowMs()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "fromMs/toMs: 单次最多查询 60 秒");
        }
        if (limit < 1 || limit > properties.getMaxQueryLimit()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "limit: 取值范围为 1–500");
        }

        List<VideoDanmaku> records = danmakuMapper.selectByTimeRange(videoId, fromMs, toMs, limit + 1, viewerId);
        boolean hasMore = records.size() > limit;
        List<DanmakuVO> list = records.stream()
                .limit(limit)
                .map(this::toVO)
                .toList();
        return new DanmakuSegmentVO(list, fromMs, toMs, hasMore);
    }

    @Override
    @Transactional
    public DanmakuVO createDanmaku(long videoId, long userId, CreateDanmakuRequest request) {
        Video video = requirePlayableVideo(videoId);
        if (video.getUserId() != null && userBlockService.hasBlockRelation(userId, video.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "存在拉黑关系，无法发送弹幕");
        }
        String content = request.content() == null ? "" : request.content().trim();
        validateContent(content);
        if (sensitiveWordChecker.contains(content)) {
            throw new BusinessException(ErrorCode.CONTENT_SENSITIVE, "content: 弹幕内容包含敏感词");
        }

        String type = normalizeEnum(request.type());
        if (!isEnum(type, DanmakuType.class)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "type: 仅支持 SCROLL、TOP、BOTTOM");
        }
        String color = request.color() == null ? "" : request.color().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_COLORS.contains(color)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "color: 仅支持预设颜色");
        }
        String fontSize = normalizeEnum(request.fontSize());
        if (!isEnum(fontSize, DanmakuFontSize.class)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "fontSize: 仅支持 SMALL、MEDIUM、LARGE");
        }

        long timeOffsetMs = request.timeOffsetMs();
        int durationSec = video.getDurationSec() == null ? 0 : video.getDurationSec();
        long maxTimeOffsetMs = Math.max(0L, durationSec) * 1000L + 1000L;
        if (timeOffsetMs < 0 || timeOffsetMs > maxTimeOffsetMs) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "timeOffsetMs: 超出视频时长范围");
        }

        enforceRateLimit(videoId, userId, content);

        VideoDanmaku danmaku = new VideoDanmaku();
        danmaku.setVideoId(videoId);
        danmaku.setUserId(userId);
        danmaku.setContent(content);
        danmaku.setTimeOffsetMs(timeOffsetMs);
        danmaku.setType(type);
        danmaku.setColor(color);
        danmaku.setFontSize(fontSize);
        danmaku.setStatus(DanmakuStatus.NORMAL.name());
        danmakuMapper.insert(danmaku);

        VideoDanmaku saved = danmakuMapper.selectById(danmaku.getId());
        return toVO(saved == null ? danmaku : saved);
    }

    @Override
    @Transactional
    public void deleteDanmaku(long danmakuId, long userId) {
        VideoDanmaku danmaku = danmakuMapper.selectById(danmakuId);
        if (danmaku == null || !DanmakuStatus.NORMAL.name().equals(danmaku.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, DANMAKU_NOT_FOUND);
        }
        if (!Objects.equals(danmaku.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_PERMISSION);
        }
        danmakuMapper.deleteById(danmakuId);
    }

    @Override
    @Transactional
    public void reportDanmaku(long danmakuId, long reporterUserId, ReportDanmakuRequest request) {
        VideoDanmaku danmaku = danmakuMapper.selectById(danmakuId);
        if (danmaku == null || !DanmakuStatus.NORMAL.name().equals(danmaku.getStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, DANMAKU_NOT_FOUND);
        }

        String reason = request.reason() == null ? "" : request.reason().trim();
        if (reason.isEmpty() || reason.length() > 100) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "reason: 举报原因需为 1–100 个字符");
        }
        String description = request.description() == null ? null : request.description().trim();
        if (description != null && description.length() > 500) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "description: 补充说明不能超过 500 个字符");
        }
        if (description != null && description.isEmpty()) {
            description = null;
        }

        Long existing = reportMapper.selectCount(Wrappers.<VideoDanmakuReport>lambdaQuery()
                .eq(VideoDanmakuReport::getDanmakuId, danmakuId)
                .eq(VideoDanmakuReport::getReporterUserId, reporterUserId));
        if (existing != null && existing > 0) {
            throw new BusinessException(ErrorCode.DUPLICATE_REPORT, "请勿重复举报同一条弹幕");
        }

        VideoDanmakuReport report = new VideoDanmakuReport();
        report.setDanmakuId(danmakuId);
        report.setReporterUserId(reporterUserId);
        report.setReason(reason);
        report.setDescription(description);
        report.setStatus("PENDING");
        try {
            reportMapper.insert(report);
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(ErrorCode.DUPLICATE_REPORT, "请勿重复举报同一条弹幕");
        }
    }

    private void enforceRateLimit(long videoId, long userId, String content) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime latest = danmakuMapper.selectLatestCreatedAt(userId);
        if (latest != null
                && latest.isAfter(now.minusNanos(properties.getMinIntervalMs() * 1_000_000L))) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "发送过于频繁，请稍后再试");
        }
        long recentCount = danmakuMapper.countByUserSince(
                userId, now.minusSeconds(properties.getRateWindowSeconds()));
        if (recentCount >= properties.getMaxPerWindow()) {
            throw new BusinessException(ErrorCode.TOO_MANY_REQUESTS, "发送过于频繁，请稍后再试");
        }
        long duplicates = danmakuMapper.countDuplicate(
                userId, videoId, content, now.minusSeconds(properties.getDuplicateWindowSeconds()));
        if (duplicates > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, DUPLICATE_CONTENT);
        }
    }

    private void validateContent(String content) {
        long codePoints = content.codePoints().count();
        if (codePoints < 1 || codePoints > properties.getMaxContentLength()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "content: 弹幕内容需为 1–100 个字符");
        }
        boolean hasIllegalChar = content.codePoints().anyMatch(codePoint ->
                Character.isISOControl(codePoint) || codePoint == 0x200B || codePoint == 0xFEFF);
        if (hasIllegalChar) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "content: 弹幕内容不能包含换行或控制字符");
        }
    }

    private Video requirePlayableVideo(long videoId) {
        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return video;
    }

    private String normalizeEnum(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private boolean isEnum(String value, Class<? extends Enum<?>> enumClass) {
        for (Enum<?> item : enumClass.getEnumConstants()) {
            if (item.name().equals(value)) {
                return true;
            }
        }
        return false;
    }

    private DanmakuVO toVO(VideoDanmaku danmaku) {
        return new DanmakuVO(
                String.valueOf(danmaku.getId()),
                String.valueOf(danmaku.getVideoId()),
                String.valueOf(danmaku.getUserId()),
                danmaku.getContent(),
                danmaku.getTimeOffsetMs(),
                danmaku.getType(),
                danmaku.getColor(),
                danmaku.getFontSize(),
                danmaku.getCreatedAt());
    }
}
