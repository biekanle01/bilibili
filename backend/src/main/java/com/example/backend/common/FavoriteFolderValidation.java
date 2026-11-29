package com.example.backend.common;

/**
 * 收藏夹名称规则：trim 后 1–20 个码点，禁止纯空白；唯一化规则与昵称一致。
 */
public final class FavoriteFolderValidation {

    public static final int MAX_NAME_CODE_POINTS = 20;

    public static final String DEFAULT_FOLDER_NAME = "默认收藏夹";

    private static final String INVALID_NAME = "name: 收藏夹名称需为 1–20 个字符";

    private FavoriteFolderValidation() {
    }

    /**
     * 校验收藏夹名称并返回 trim 后的展示值。
     */
    public static String requireValidName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        int length = ProfileValidation.codePointLength(name);
        if (length < 1 || length > MAX_NAME_CODE_POINTS) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, INVALID_NAME);
        }
        return name;
    }

    public static String normalize(String name) {
        return ProfileValidation.normalize(name);
    }
}
