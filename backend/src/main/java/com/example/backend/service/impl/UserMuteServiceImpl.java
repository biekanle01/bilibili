package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.UserMute;
import com.example.backend.mapper.UserMapper;
import com.example.backend.mapper.UserMuteMapper;
import com.example.backend.service.UserMuteService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户内容屏蔽实现：只记录当前用户自己的屏蔽关系，不改变对方的数据与互动权限。
 */
@Service
@RequiredArgsConstructor
public class UserMuteServiceImpl extends ServiceImpl<UserMuteMapper, UserMute>
        implements UserMuteService {

    private static final String USER_NOT_FOUND = "用户不存在或已注销";
    private static final String SELF_MUTE = "不能屏蔽自己";

    private final UserMuteMapper muteMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public void mute(long currentUserId, long targetUserId) {
        if (currentUserId == targetUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SELF_MUTE);
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        // 唯一索引 + upsert 保证并发重复屏蔽不会产生重复关系。
        muteMapper.upsertMute(currentUserId, targetUserId);
    }

    @Override
    @Transactional
    public void unmute(long currentUserId, long targetUserId) {
        if (currentUserId == targetUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SELF_MUTE);
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        // 只更新当前登录用户自己的屏蔽关系，重复取消幂等。
        muteMapper.softDeleteMute(currentUserId, targetUserId);
    }

    @Override
    public boolean isMuted(long muterId, long mutedId) {
        return muteMapper.countActive(muterId, mutedId) > 0;
    }

    @Override
    public Set<Long> mutedUserIds(long muterId) {
        return new HashSet<>(muteMapper.selectMutedUserIds(muterId));
    }

    @Override
    public PageResult<UserSummaryVO> pageMuted(long userId, int page, int size) {
        Page<UserSummaryRow> result = muteMapper.selectMuted(new Page<>(page, size), userId);
        List<UserSummaryVO> list = result.getRecords().stream()
                .map(this::toVO)
                .toList();
        boolean hasMore = (long) page * size < result.getTotal();
        return new PageResult<>(list, result.getCurrent(), result.getSize(), result.getTotal(), hasMore);
    }

    private UserSummaryVO toVO(UserSummaryRow row) {
        return new UserSummaryVO(
                String.valueOf(row.getId()),
                row.getNickname(),
                row.getAvatarUrl(),
                row.getBio(),
                Boolean.TRUE.equals(row.getFollowed()));
    }
}
