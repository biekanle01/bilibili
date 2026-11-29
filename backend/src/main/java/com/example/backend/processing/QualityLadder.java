package com.example.backend.processing;

import java.util.ArrayList;
import java.util.List;

/**
 * 清晰度阶梯：仅生成不高于原始分辨率的档位，并正确处理横屏与竖屏。
 *
 * <p>以原始视频的短边作为清晰度判断基准：横屏按高度、竖屏按宽度。
 * 短边低于最低档位时不生成任何版本，避免把低分辨率视频放大成虚假高清。</p>
 */
public final class QualityLadder {

    private static final int[] TIERS = {360, 480, 720, 1080};

    private QualityLadder() {
    }

    /**
     * 计算当前原始分辨率可生成的清晰度版本，按从低到高排序。
     */
    public static List<QualityTarget> resolve(int width, int height) {
        if (width <= 0 || height <= 0) {
            return List.of();
        }
        boolean portrait = height > width;
        int sourceShortSide = Math.min(width, height);
        List<QualityTarget> targets = new ArrayList<>();
        for (int tier : TIERS) {
            if (tier > sourceShortSide) {
                continue;
            }
            int targetWidth;
            int targetHeight;
            if (portrait) {
                targetWidth = tier;
                targetHeight = even(Math.round((float) height * tier / width));
                if (targetHeight < tier) {
                    continue;
                }
            } else {
                targetHeight = tier;
                targetWidth = even(Math.round((float) width * tier / height));
                if (targetWidth < tier) {
                    continue;
                }
            }
            targets.add(new QualityTarget(
                    tier + "P", tier, targetWidth, targetHeight, tier, portrait));
        }
        return targets;
    }

    private static int even(int value) {
        int next = Math.max(2, value);
        return next % 2 == 0 ? next : next - 1;
    }
}
