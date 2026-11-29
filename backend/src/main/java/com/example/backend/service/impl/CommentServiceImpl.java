package com.example.backend.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.common.NotificationTargetType;
import com.example.backend.common.NotificationType;
import com.example.backend.common.VideoProcessingStatus;
import com.example.backend.dto.CommentMentionRow;
import com.example.backend.dto.CreateCommentRequest;
import com.example.backend.dto.UpdateCommentRequest;
import com.example.backend.entity.User;
import com.example.backend.entity.Video;
import com.example.backend.entity.VideoComment;
import com.example.backend.event.NotificationCreateEvent;
import com.example.backend.event.NotificationPublisher;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.VideoCommentMapper;
import com.example.backend.mapper.VideoCommentMentionMapper;
import com.example.backend.mapper.VideoMapper;
import com.example.backend.service.CommentService;
import com.example.backend.service.UserBlockService;
import com.example.backend.service.UserMuteService;
import com.example.backend.vo.CommentMentionVO;
import com.example.backend.vo.CommentVO;
import com.example.backend.vo.PageResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 视频评论实现：分页查询、发表/编辑（含 @ 用户）、作者删除，并在事务内发布通知事件。
 */
@Service
@RequiredArgsConstructor
public class CommentServiceImpl implements CommentService {

    private static final int MAX_CONTENT_LENGTH = 500;
    private static final int MAX_MENTIONS = 10;
    private static final String VIDEO_NOT_FOUND = "视频不存在或已删除";
    private static final String COMMENT_NOT_FOUND = "评论不存在或已删除";
    private static final String PARENT_NOT_FOUND = "被回复的评论不存在或已删除";
    private static final String NO_DELETE_PERMISSION = "无权删除该评论";
    private static final String NO_EDIT_PERMISSION = "无权编辑该评论";
    private static final String MENTION_USER_NOT_FOUND = "mentionUserIds: 提及的用户不存在";
    private static final String MENTION_LIMIT_EXCEEDED = "mentionUserIds: 最多提及 10 个用户";
    private static final String MENTION_CONTENT_MISMATCH = "mentionUserIds: 提及内容与评论正文不一致";
    private static final String DELETED_AUTHOR = "已注销用户";

    private final VideoCommentMapper commentMapper;
    private final VideoCommentMentionMapper mentionMapper;
    private final VideoMapper videoMapper;
    private final UserMapper userMapper;
    private final NotificationPublisher notificationPublisher;
    private final UserBlockService userBlockService;
    private final UserMuteService userMuteService;

    @Override
    public PageResult<CommentVO> pageComments(long videoId, int page, int size, Long viewerId) {
        requireVideo(videoId);
        Set<Long> mutedUserIds = viewerId == null
                ? Set.of()
                : userMuteService.mutedUserIds(viewerId);
        Page<VideoComment> pageRequest = new Page<>(page, size);
        Page<VideoComment> result = commentMapper.selectPage(pageRequest,
                Wrappers.<VideoComment>lambdaQuery()
                        .eq(VideoComment::getVideoId, videoId)
                        .notIn(!mutedUserIds.isEmpty(), VideoComment::getUserId, mutedUserIds)
                        .orderByDesc(VideoComment::getCreatedAt)
                        .orderByDesc(VideoComment::getId));

        Map<Long, String> nicknames = loadNicknames(result.getRecords());
        Map<Long, VideoComment> parents = loadParents(result.getRecords());
        Map<Long, String> parentNicknames = loadNicknames(parents.values());
        Map<Long, List<CommentMentionVO>> mentions = loadMentions(result.getRecords());
        List<CommentVO> list = result.getRecords().stream()
                .map(comment -> {
                    VideoComment parent = comment.getParentId() == null
                            ? null
                            : parents.get(comment.getParentId());
                    String parentNickname = parent == null
                            ? null
                            : parentNicknames.getOrDefault(parent.getUserId(), DELETED_AUTHOR);
                    return toVO(comment, nicknames.getOrDefault(comment.getUserId(), DELETED_AUTHOR),
                            parent, parentNickname,
                            mentions.getOrDefault(comment.getId(), List.of()));
                })
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    @Override
    @Transactional
    public CommentVO createComment(long videoId, long userId, CreateCommentRequest request) {
        Video video = requireVideo(videoId);
        String content = requireContent(request.content());
        assertNoBlockRelation(userId, video.getUserId(), "存在拉黑关系，无法评论");

        VideoComment parent = null;
        if (request.parentId() != null) {
            parent = commentMapper.selectById(request.parentId());
            if (parent == null || !Objects.equals(parent.getVideoId(), videoId)) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, PARENT_NOT_FOUND);
            }
            // 评论回复同样执行拉黑权限检查，避免绕过顶层评论限制。
            assertNoBlockRelation(userId, parent.getUserId(), "存在拉黑关系，无法回复该评论");
        }

        List<MentionedUser> mentions = resolveMentions(userId, content, request.mentionUserIds(), Set.of());

        VideoComment comment = new VideoComment();
        comment.setVideoId(videoId);
        comment.setUserId(userId);
        comment.setParentId(parent == null ? null : parent.getId());
        comment.setContent(content);
        commentMapper.insert(comment);
        saveMentions(comment.getId(), mentions);

        VideoComment saved = commentMapper.selectById(comment.getId());
        User author = userMapper.selectById(userId);
        String nickname = author == null ? DELETED_AUTHOR : author.getNickname();
        VideoComment persisted = saved == null ? comment : saved;

        String parentNickname = null;
        if (parent != null) {
            User parentAuthor = userMapper.selectById(parent.getUserId());
            parentNickname = parentAuthor == null ? DELETED_AUTHOR : parentAuthor.getNickname();
        }

        publishNotificationEvent(video, parent, persisted, userId, content);
        publishMentionNotifications(video, persisted, userId, content, mentions);
        return toVO(persisted, nickname, parent, parentNickname, toMentionVOs(mentions));
    }

    @Override
    @Transactional
    public CommentVO updateComment(long commentId, long userId, UpdateCommentRequest request) {
        VideoComment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, COMMENT_NOT_FOUND);
        }
        if (!Objects.equals(comment.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_EDIT_PERMISSION);
        }
        String content = requireContent(request.content());
        Set<Long> previousMentionIds = loadMentionRows(commentId).stream()
                .map(CommentMentionRow::getMentionedUserId)
                .collect(Collectors.toSet());
        List<MentionedUser> mentions = resolveMentions(userId, content,
                request.mentionUserIds(), previousMentionIds);

        VideoComment update = new VideoComment();
        update.setId(commentId);
        update.setContent(content);
        commentMapper.updateById(update);
        comment.setContent(content);

        mentionMapper.deleteByCommentId(commentId);
        saveMentions(commentId, mentions);

        Video video = videoMapper.selectById(comment.getVideoId());
        List<MentionedUser> addedMentions = mentions.stream()
                .filter(mention -> !previousMentionIds.contains(mention.userId()))
                .toList();
        if (video != null) {
            publishMentionNotifications(video, comment, userId, content, addedMentions);
        }

        VideoComment parent = comment.getParentId() == null
                ? null
                : commentMapper.selectById(comment.getParentId());
        String parentNickname = null;
        if (parent != null) {
            User parentAuthor = userMapper.selectById(parent.getUserId());
            parentNickname = parentAuthor == null ? DELETED_AUTHOR : parentAuthor.getNickname();
        }
        User author = userMapper.selectById(userId);
        String nickname = author == null ? DELETED_AUTHOR : author.getNickname();
        return toVO(comment, nickname, parent, parentNickname, toMentionVOs(mentions));
    }

    @Override
    @Transactional
    public void deleteComment(long commentId, long userId) {
        VideoComment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, COMMENT_NOT_FOUND);
        }
        if (!Objects.equals(comment.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, NO_DELETE_PERMISSION);
        }
        commentMapper.deleteById(commentId);
        mentionMapper.deleteByCommentId(commentId);
    }

    /**
     * 顶层评论通知视频作者；回复只通知被回复评论的作者，避免重复通知。
     */
    private void publishNotificationEvent(Video video, VideoComment parent, VideoComment comment,
                                          long senderId, String content) {
        if (parent != null) {
            if (!Objects.equals(parent.getUserId(), senderId)) {
                notificationPublisher.publishAfterCommit(new NotificationCreateEvent(
                        parent.getUserId(), senderId, NotificationType.COMMENT_REPLY,
                        NotificationTargetType.COMMENT, comment.getId(), video.getId(), content));
            }
            return;
        }
        if (video.getUserId() != null && !Objects.equals(video.getUserId(), senderId)) {
            notificationPublisher.publishAfterCommit(new NotificationCreateEvent(
                    video.getUserId(), senderId, NotificationType.VIDEO_COMMENT,
                    NotificationTargetType.VIDEO, video.getId(), null, content));
        }
    }

    /**
     * 对被提及用户发送评论提及通知；作者本人与重复用户已在校验阶段排除。
     */
    private void publishMentionNotifications(Video video, VideoComment comment, long senderId,
                                             String content, List<MentionedUser> mentions) {
        for (MentionedUser mention : mentions) {
            if (Objects.equals(mention.userId(), senderId)) {
                continue;
            }
            notificationPublisher.publishAfterCommit(new NotificationCreateEvent(
                    mention.userId(), senderId, NotificationType.COMMENT_MENTION,
                    NotificationTargetType.COMMENT, comment.getId(), video.getId(), content));
        }
    }

    private String requireContent(String rawContent) {
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty() || content.length() > MAX_CONTENT_LENGTH) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "content: 评论内容需为 1–500 个字符");
        }
        return content;
    }

    /**
     * 校验前端选择的提及用户：去重、限制数量、用户必须存在，且正文确实包含 @昵称。
     */
    private List<MentionedUser> resolveMentions(long authorId, String content,
                                                List<Long> mentionUserIds,
                                                Set<Long> previousMentionIds) {
        if (mentionUserIds == null || mentionUserIds.isEmpty()) {
            return List.of();
        }
        List<Long> uniqueIds = mentionUserIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (uniqueIds.size() > MAX_MENTIONS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, MENTION_LIMIT_EXCEEDED);
        }
        Map<Long, User> users = userMapper.selectBatchIds(uniqueIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        if (users.size() != uniqueIds.size()) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, MENTION_USER_NOT_FOUND);
        }
        List<MentionedUser> mentions = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (Long id : uniqueIds) {
            User user = users.get(id);
            if (user == null) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, MENTION_USER_NOT_FOUND);
            }
            if (Objects.equals(id, authorId)) {
                continue;
            }
            // 编辑时保留的旧提及允许正文仍是历史昵称快照，避免改名后无法保存。
            if (!previousMentionIds.contains(id) && !content.contains("@" + user.getNickname())) {
                throw new BusinessException(ErrorCode.BAD_REQUEST, MENTION_CONTENT_MISMATCH);
            }
            if (seen.add(id)) {
                mentions.add(new MentionedUser(id, user.getNickname()));
            }
        }
        return mentions;
    }

    private void saveMentions(long commentId, List<MentionedUser> mentions) {
        for (MentionedUser mention : mentions) {
            mentionMapper.insertIgnore(commentId, mention.userId(), mention.nickname());
        }
    }

    private List<CommentMentionRow> loadMentionRows(long commentId) {
        return mentionMapper.selectByCommentIds(List.of(commentId));
    }

    private Map<Long, List<CommentMentionVO>> loadMentions(List<VideoComment> comments) {
        Set<Long> commentIds = comments.stream()
                .map(VideoComment::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (commentIds.isEmpty()) {
            return Map.of();
        }
        return mentionMapper.selectByCommentIds(commentIds).stream()
                .collect(Collectors.groupingBy(
                        CommentMentionRow::getCommentId,
                        Collectors.mapping(row -> new CommentMentionVO(
                                String.valueOf(row.getMentionedUserId()), row.getMentionedNickname()),
                                Collectors.toList())));
    }

    private List<CommentMentionVO> toMentionVOs(List<MentionedUser> mentions) {
        return mentions.stream()
                .map(mention -> new CommentMentionVO(
                        String.valueOf(mention.userId()), mention.nickname()))
                .toList();
    }

    /**
     * 拉黑双方不能互相评论；目标作者为空（历史视频）时跳过。
     */
    private void assertNoBlockRelation(long userId, Long targetUserId, String message) {
        if (targetUserId != null && userBlockService.hasBlockRelation(userId, targetUserId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, message);
        }
    }

    private Video requireVideo(long videoId) {        Video video = videoMapper.selectById(videoId);
        if (video == null
                || !VideoProcessingStatus.COMPLETED.name().equals(video.getProcessingStatus())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, VIDEO_NOT_FOUND);
        }
        return video;
    }

    private Map<Long, VideoComment> loadParents(List<VideoComment> comments) {
        Set<Long> parentIds = comments.stream()
                .map(VideoComment::getParentId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (parentIds.isEmpty()) {
            return Map.of();
        }
        return commentMapper.selectBatchIds(parentIds).stream()
                .collect(Collectors.toMap(VideoComment::getId, Function.identity()));
    }

    private Map<Long, String> loadNicknames(Collection<VideoComment> comments) {
        Set<Long> userIds = comments.stream()
                .map(VideoComment::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname));
    }

    private CommentVO toVO(VideoComment comment, String nickname,
                           VideoComment parent, String parentNickname,
                           List<CommentMentionVO> mentions) {
        return new CommentVO(
                String.valueOf(comment.getId()),
                String.valueOf(comment.getVideoId()),
                String.valueOf(comment.getUserId()),
                nickname,
                comment.getParentId() == null ? null : String.valueOf(comment.getParentId()),
                parentNickname,
                comment.getContent(),
                mentions,
                comment.getCreatedAt());
    }

    private record MentionedUser(long userId, String nickname) {
    }
}
