package com.example.backend.common;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

/**
 * 头像图片安全处理：真实解码校验、尺寸限制、重新编码去除元数据。
 *
 * <p>仅依赖 JDK ImageIO，支持 JPEG / PNG 解码与重编码；WebP 在缺少解码插件时
 * 只能校验魔数并透传（仍需审核服务兜底），不会仅凭扩展名判定安全。</p>
 */
public final class ImageSanitizer {

    public static final int MIN_DIMENSION = 16;
    public static final int MAX_DIMENSION = 8192;

    private ImageSanitizer() {
    }

    public static SanitizedImage sanitize(byte[] raw, ImageTypeDetector.ImageType type) {
        if (raw == null || raw.length == 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "file: 头像文件不能为空");
        }
        if ("webp".equals(type.extension())) {
            return new SanitizedImage(raw, "webp", "image/webp", null, null);
        }
        BufferedImage image;
        int width;
        int height;
        // 先读取头部维度再解码，避免超大解压图片在尺寸校验前耗尽内存
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(raw))) {
            if (input == null) {
                throw new BusinessException(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new BusinessException(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                width = reader.getWidth(0);
                height = reader.getHeight(0);
                requireReasonableDimensions(width, height);
                image = reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
        }
        if (image == null) {
            throw new BusinessException(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
        }
        try {
            boolean jpeg = "jpg".equals(type.extension());
            BufferedImage output = jpeg ? toRgb(image) : image;
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            if (!ImageIO.write(output, jpeg ? "jpg" : "png", buffer)) {
                throw new BusinessException(ErrorCode.AVATAR_TYPE_UNSUPPORTED);
            }
            return new SanitizedImage(buffer.toByteArray(), type.extension(), type.contentType(), width, height);
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "头像处理失败，请稍后重试");
        }
    }

    private static void requireReasonableDimensions(int width, int height) {
        if (width < MIN_DIMENSION || height < MIN_DIMENSION
                || width > MAX_DIMENSION || height > MAX_DIMENSION) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "file: 头像尺寸需在 " + MIN_DIMENSION + "×" + MIN_DIMENSION
                            + " 到 " + MAX_DIMENSION + "×" + MAX_DIMENSION + " 像素之间");
        }
    }

    private static BufferedImage toRgb(BufferedImage source) {
        BufferedImage rgb = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = rgb.createGraphics();
        try {
            graphics.drawImage(source, 0, 0, java.awt.Color.WHITE, null);
        } finally {
            graphics.dispose();
        }
        return rgb;
    }

    /**
     * 处理后的图片字节与元信息。
     */
    public record SanitizedImage(byte[] bytes, String extension, String contentType,
                                 Integer width, Integer height) {
    }
}
