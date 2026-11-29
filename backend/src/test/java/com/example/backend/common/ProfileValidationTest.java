package com.example.backend.common;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProfileValidationTest {

    @Test
    void codePointLength_shouldCountSurrogatePairsAsOne() {
        assertThat(ProfileValidation.codePointLength("😀")).isEqualTo(1);
        assertThat(ProfileValidation.codePointLength("😀😀")).isEqualTo(2);
    }

    @Test
    void normalize_shouldApplyNfkcLowercaseAndCollapseWhitespace() {
        assertThat(ProfileValidation.normalize("  ＡＢＣ　　D  ")).isEqualTo("abc d");
        assertThat(ProfileValidation.normalize("Alice   Smith")).isEqualTo("alice smith");
    }

    @Test
    void requireValidNickname_shouldTrimAndKeepCase() {
        assertThat(ProfileValidation.requireValidNickname("  Alice  ")).isEqualTo("Alice");
    }

    @Test
    void requireValidNickname_shouldAcceptTwoAndSixteenCodePoints() {
        assertThat(ProfileValidation.requireValidNickname("ab")).isEqualTo("ab");
        assertThat(ProfileValidation.requireValidNickname("abcdefghijklmnop")).isEqualTo("abcdefghijklmnop");
        assertThat(ProfileValidation.requireValidNickname("😀😀")).isEqualTo("😀😀");
    }

    @Test
    void requireValidNickname_shouldRejectOutOfRangeAndControlCharacters() {
        assertThatThrownBy(() -> ProfileValidation.requireValidNickname("a"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProfileValidation.requireValidNickname("abcdefghijklmnopq"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProfileValidation.requireValidNickname("bad\nname"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProfileValidation.requireValidNickname("bad\tname"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProfileValidation.requireValidNickname("   "))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProfileValidation.requireValidNickname("　　"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void requireValidBio_shouldTrimAndClearBlank() {
        assertThat(ProfileValidation.requireValidBio("  你好  ")).isEqualTo("你好");
        assertThat(ProfileValidation.requireValidBio("   ")).isNull();
        assertThat(ProfileValidation.requireValidBio(null)).isNull();
    }

    @Test
    void requireValidBio_shouldLimitByCodePoints() {
        assertThat(ProfileValidation.requireValidBio("😀".repeat(200))).hasSize(400);
        assertThatThrownBy(() -> ProfileValidation.requireValidBio("😀".repeat(201)))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> ProfileValidation.requireValidBio("a".repeat(201)))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void requireValidNormalized_shouldRecomputeLengthAfterNfkcExpansion() {
        // 兼容字符在 NFKC 下会展开为多个码点，唯一化长度必须按展开后的结果计算
        assertThat(ProfileValidation.normalize("㍿㍿")).isEqualTo("株式会社株式会社");
        assertThat(ProfileValidation.requireValidNormalized("㍿㍿"))
                .isEqualTo("株式会社株式会社")
                .hasSize(8);
        assertThat(ProfileValidation.requireValidNormalized("ＡＢＣ")).isEqualTo("abc");
    }

    @Test
    void requireValidNormalized_shouldRejectWhenExpandedBeyondLimit() {
        String expanded = "㍿".repeat(ProfileValidation.MAX_NORMALIZED_CODE_POINTS / 4 + 1);
        assertThat(ProfileValidation.codePointLength(ProfileValidation.normalize(expanded)))
                .isGreaterThan(ProfileValidation.MAX_NORMALIZED_CODE_POINTS);
        assertThatThrownBy(() -> ProfileValidation.requireValidNormalized(expanded))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void requireValidNormalized_shouldMatchUniqueIndexRule() {
        // 全角、大小写、空白差异必须归一到同一个唯一键
        assertThat(ProfileValidation.requireValidNormalized("  Ａlice　Smith "))
                .isEqualTo(ProfileValidation.requireValidNormalized("alice smith"));
    }

    @Test
    void truncate_shouldCutByCodePoints() {
        assertThat(ProfileValidation.truncate("abcdefghijklmnopqr", 16)).isEqualTo("abcdefghijklmnop");
        assertThat(ProfileValidation.truncate("short", 16)).isEqualTo("short");
        assertThat(ProfileValidation.truncate("😀😀😀", 2)).isEqualTo("😀😀");
    }

    @Test
    void sensitiveWordChecker_shouldMatchCaseAndWhitespaceVariants() {
        SensitiveWordChecker checker = new SensitiveWordChecker();

        assertThat(checker.contains("badword")).isTrue();
        assertThat(checker.contains("BADWORD")).isTrue();
        assertThat(checker.contains("b a d w o r d")).isTrue();
        assertThat(checker.contains("善良的用户")).isFalse();
    }
}
