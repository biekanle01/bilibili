package com.example.backend.service;

import com.example.backend.common.AvatarReviewStatus;

/**
 * 头像内容审核服务抽象。具体第三方平台通过配置接入，业务代码不写死供应商。
 */
public interface AvatarReviewService {

    ReviewOutcome review(String imageFormat, long fileSize, byte[] content);

    record ReviewOutcome(AvatarReviewStatus status, String note) {
        public static ReviewOutcome pending(String note) {
            return new ReviewOutcome(AvatarReviewStatus.PENDING, note);
        }

        public static ReviewOutcome approved(String note) {
            return new ReviewOutcome(AvatarReviewStatus.APPROVED, note);
        }

        public static ReviewOutcome rejected(String note) {
            return new ReviewOutcome(AvatarReviewStatus.REJECTED, note);
        }
    }
}
