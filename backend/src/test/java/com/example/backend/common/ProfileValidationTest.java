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
