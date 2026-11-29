package com.example.backend.common;

import java.text.Normalizer;
import java.util.Locale;

/**
 * 昵称领域规则：trim、按码点 2–16、拒绝控制字符与纯空白，并生成唯一化昵称。
 */
public final class ProfileValidation {

    public static final int MIN_CODE_POINTS = 2;

    public static final int MAX_CODE_POINTS = 16;

    public static final int MAX_BIO_CODE_POINTS = 200;

    /**
     * 规范化昵称的最大码点数。NFKC 可能把兼容字符展开为多个码点，因此规范化结果
     * 与展示长度分开校验，数据库列按该上限扩容。
     */
    public static final int MAX_NORMALIZED_CODE_POINTS = 64;

    private static final String INVALID_NICKNAME = "nickname: 昵称长度需为 2–16 个字符，且不能包含控制字符";

    private static final String INVALID_BIO = "bio: 个人简介不能超过 200 个字符";

    private ProfileValidation() {
    }

    /**
     * 校验昵称并返回 trim 后的展示值（保留大小写）。
     */
    public static String requireValidNickname(String rawNickname) {
        String nickname = rawNickname == null ? "" : rawNickname.trim();
        if (!isValidFormat(nickname)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_NICKNAME);
        }
        return nickname;
    }

    /**
     * 校验个人简介并返回 trim 后的展示值；空字符串返回 null 表示清空简介。
     */
    public static String requireValidBio(String rawBio) {
        if (rawBio == null) {
            return null;
        }
        String bio = rawBio.trim();
        if (bio.isEmpty()) {
            return null;
        }
        if (codePointLength(bio) > MAX_BIO_CODE_POINTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_BIO);
        }
        return bio;
    }

    public static boolean isValidFormat(String nickname) {
        if (nickname == null) {
            return false;
        }
        int length = codePointLength(nickname);
        if (length < MIN_CODE_POINTS || length > MAX_CODE_POINTS) {
            return false;
        }
        if (normalize(nickname).isEmpty()) {
            return false;
        }
        return nickname.codePoints().noneMatch(ProfileValidation::isForbidden);
    }

    public static int codePointLength(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }

    /**
     * 计算唯一化昵称，并校验规范化后的码点长度与唯一性使用完全一致的规则。
     *
     * @throws BusinessException 规范化结果为空或超过 {@link #MAX_NORMALIZED_CODE_POINTS}
     */
    public static String requireValidNormalized(String nickname) {
        String normalized = normalize(nickname);
        int length = codePointLength(normalized);
        if (length == 0 || length > MAX_NORMALIZED_CODE_POINTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "nickname: 昵称规范化后长度需为 1–" + MAX_NORMALIZED_CODE_POINTS + " 个字符");
        }
        return normalized;
    }

    /**
     * 唯一化昵称：NFKC → 空白折叠 → 小写（Locale.ROOT）。
     */
    public static String normalize(String nickname) {
        if (nickname == null) {
            return "";
        }
        String nfkc = Normalizer.normalize(nickname.trim(), Normalizer.Form.NFKC);
        StringBuilder builder = new StringBuilder(nfkc.length());
        boolean pendingSpace = false;
        for (int index = 0; index < nfkc.length(); ) {
            int codePoint = nfkc.codePointAt(index);
            index += Character.charCount(codePoint);
            if (isSpace(codePoint)) {
                pendingSpace = builder.length() > 0;
            } else {
                if (pendingSpace) {
                    builder.append(' ');
                    pendingSpace = false;
                }
                builder.appendCodePoint(codePoint);
            }
        }
        return builder.toString().toLowerCase(Locale.ROOT);
    }

    /**
     * 按码点截断，超长时保留前 maxCodePoints 个码点。
     */
    public static String truncate(String value, int maxCodePoints) {
        if (value == null) {
            return null;
        }
        if (codePointLength(value) <= maxCodePoints) {
            return value;
        }
        return value.substring(0, value.offsetByCodePoints(0, maxCodePoints));
    }

    private static boolean isForbidden(int codePoint) {
        return Character.isISOControl(codePoint)
                || Character.getType(codePoint) == Character.LINE_SEPARATOR
                || Character.getType(codePoint) == Character.PARAGRAPH_SEPARATOR;
    }

    private static boolean isSpace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }
}
