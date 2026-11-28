package com.example.backend.common;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码，业务码与 HTTP 状态码同时生效。
 */
public enum ErrorCode {

    SUCCESS(0, "ok", HttpStatus.OK),
    BAD_REQUEST(40001, "参数错误", HttpStatus.BAD_REQUEST),
    NOT_FOUND(40401, "资源不存在", HttpStatus.NOT_FOUND),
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
