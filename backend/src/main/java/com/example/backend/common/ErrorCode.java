package com.example.backend.common;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码，业务码与 HTTP 状态码同时生效。
 */
public enum ErrorCode {

    SUCCESS(0, "ok", HttpStatus.OK),
    BAD_REQUEST(40001, "参数错误", HttpStatus.BAD_REQUEST),
    NICKNAME_SENSITIVE(40002, "昵称包含敏感词", HttpStatus.BAD_REQUEST),
    CONTENT_SENSITIVE(40003, "内容包含敏感词", HttpStatus.BAD_REQUEST),
    PASSWORD_INCORRECT(40005, "当前密码不正确", HttpStatus.BAD_REQUEST),
    PASSWORD_RESET_TOKEN_INVALID(40006, "重置凭证无效或已过期", HttpStatus.BAD_REQUEST),
    AVATAR_REVIEW_REJECTED(40007, "头像未通过审核，无法使用", HttpStatus.BAD_REQUEST),
    AVATAR_PENDING_REVIEW(40008, "头像正在审核中，暂不可使用", HttpStatus.BAD_REQUEST),
    UNAUTHORIZED(40101, "未登录或登录已过期", HttpStatus.UNAUTHORIZED),
    FORBIDDEN(40301, "无权操作", HttpStatus.FORBIDDEN),
    NOT_FOUND(40401, "资源不存在", HttpStatus.NOT_FOUND),
    CONFLICT(40901, "数据已存在", HttpStatus.CONFLICT),
    NICKNAME_TAKEN(40902, "昵称已被占用", HttpStatus.CONFLICT),
    PROFILE_VERSION_CONFLICT(40903, "资料版本冲突，请刷新后重试", HttpStatus.CONFLICT),
    DUPLICATE_REPORT(40904, "请勿重复举报同一条弹幕", HttpStatus.CONFLICT),
    REPORT_ALREADY_REVIEWED(40905, "该举报已完成审核", HttpStatus.CONFLICT),
    AVATAR_TOO_LARGE(41301, "头像文件超过 5 MB", HttpStatus.PAYLOAD_TOO_LARGE),
    AVATAR_TYPE_UNSUPPORTED(41501, "头像仅支持 JPG、PNG、WebP 格式", HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    COVER_TOO_LARGE(41302, "封面文件超过 5 MB", HttpStatus.PAYLOAD_TOO_LARGE),
    COVER_TYPE_UNSUPPORTED(41502, "封面仅支持 JPG、PNG、WebP 格式", HttpStatus.UNSUPPORTED_MEDIA_TYPE),
    TOO_MANY_REQUESTS(42901, "发送过于频繁，请稍后再试", HttpStatus.TOO_MANY_REQUESTS),
    INTERNAL_ERROR(50000, "服务器异常", HttpStatus.INTERNAL_SERVER_ERROR);

    private final int code;
    private final String message;
    private final HttpStatus httpStatus;

    ErrorCode(int code, String message, HttpStatus httpStatus) {
        this.code = code;
        this.message = message;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }
}
