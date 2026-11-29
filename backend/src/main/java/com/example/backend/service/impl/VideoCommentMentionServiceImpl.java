package com.example.backend.service.impl;

import com.example.backend.entity.VideoCommentMention;
import com.example.backend.mapper.VideoCommentMentionMapper;
import com.example.backend.service.VideoCommentMentionService;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 评论提及用户关系 服务实现类
 * </p>
 *
 * @author backend
 * @since 2026-11-29
 */
@Service
public class VideoCommentMentionServiceImpl extends ServiceImpl<VideoCommentMentionMapper, VideoCommentMention> implements VideoCommentMentionService {

}
