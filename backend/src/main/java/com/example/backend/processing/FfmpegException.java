package com.example.backend.processing;

/**
 * FFmpeg/FFprobe 执行异常。
 */
public class FfmpegException extends RuntimeException {

    public FfmpegException(String message) {
        super(message);
    }

    public FfmpegException(String message, Throwable cause) {
        super(message, cause);
    }
}
