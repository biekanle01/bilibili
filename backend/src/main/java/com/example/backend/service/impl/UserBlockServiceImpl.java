package com.example.backend.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.backend.common.BusinessException;
import com.example.backend.common.ErrorCode;
import com.example.backend.dto.UserSummaryRow;
import com.example.backend.entity.UserBlock;
import com.example.backend.mapper.UserBlockMapper;
import com.example.backend.mapper.UserFollowMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.service.UserBlockService;
import com.example.backend.vo.PageResult;
import com.example.backend.vo.UserSummaryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户拉黑关系实现：拉黑后解除双方关注关系，并作为后续互动权限校验依据。
 * 所有写操作均以 JWT 当前用户作为发起者，目标用户只来自路径参数。
 */
@Service
@RequiredArgsConstructor
public class UserBlockServiceImpl extends ServiceImpl<UserBlockMapper, UserBlock>
        implements UserBlockService {

    private static final String USER_NOT_FOUND = "用户不存在或已注销";
    private static final String SELF_BLOCK = "不能拉黑自己";

    private final UserBlockMapper blockMapper;
    private final UserFollowMapper followMapper;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public void block(long currentUserId, long targetUserId) {
        if (currentUserId == targetUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SELF_BLOCK);
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        // 唯一索引 + upsert 保证并发重复拉黑不会产生重复关系。
        blockMapper.upsertBlock(currentUserId, targetUserId);
        // 拉黑后解除双方已有的关注关系；解除拉黑不会自动恢复。
        followMapper.softDeleteFollow(currentUserId, targetUserId);
        followMapper.softDeleteFollow(targetUserId, currentUserId);
    }

    @Override
    @Transactional
    public void unblock(long currentUserId, long targetUserId) {
        if (currentUserId == targetUserId) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, SELF_BLOCK);
        }
        if (userMapper.selectById(targetUserId) == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, USER_NOT_FOUND);
        }
        // 只更新当前登录用户自己的拉黑关系，重复解除幂等。
        blockMapper.softDeleteBlock(currentUserId, targetUserId);
    }

    @Override
    public boolean hasBlocked(long blockerId, long blockedId) {
        return blockMapper.countActive(blockerId, blockedId) > 0;
    }

    @Override
    public boolean hasBlockRelation(long userId, long otherUserId) {
        if (userId == otherUserId) {
            return false;
        }
        return blockMapper.countBetween(userId, otherUserId) > 0;
    }

    @Override
    public PageResult<UserSummaryVO> pageBlocked(long userId, int page, int size) {
        Page<UserSummaryRow> result = blockMapper.selectBlocked(new Page<>(page, size), userId);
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
