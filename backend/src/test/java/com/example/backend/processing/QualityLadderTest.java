package com.example.backend.processing;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class QualityLadderTest {

    @Test
    void resolve_shouldGenerateAllTiersFor1080pLandscape() {
        List<QualityTarget> targets = QualityLadder.resolve(1920, 1080);

        assertThat(targets).extracting(QualityTarget::label)
                .containsExactly("360P", "480P", "720P", "1080P");
        assertThat(targets).allSatisfy(target -> {
            assertThat(target.width() % 2).isZero();
            assertThat(target.height() % 2).isZero();
        });
        assertThat(targets.get(3).width()).isEqualTo(1920);
        assertThat(targets.get(3).height()).isEqualTo(1080);
    }

    @Test
    void resolve_shouldNotUpscaleWhenSourceIs720p() {
        List<QualityTarget> targets = QualityLadder.resolve(1280, 720);

        assertThat(targets).extracting(QualityTarget::label)
                .containsExactly("360P", "480P", "720P");
        assertThat(targets).noneMatch(target -> "1080P".equals(target.label()));
    }

    @Test
    void resolve_shouldHandlePortraitByWidth() {
        List<QualityTarget> targets = QualityLadder.resolve(1080, 1920);

        assertThat(targets).extracting(QualityTarget::label)
                .containsExactly("360P", "480P", "720P", "1080P");
        assertThat(targets).allMatch(QualityTarget::portrait);
        assertThat(targets.get(3).width()).isEqualTo(1080);
        assertThat(targets.get(3).height()).isEqualTo(1920);
    }

    @Test
    void resolve_shouldReturnEmptyWhenSourceBelowLowestTier() {
        assertThat(QualityLadder.resolve(320, 240)).isEmpty();
        assertThat(QualityLadder.resolve(0, 0)).isEmpty();
    }
}
