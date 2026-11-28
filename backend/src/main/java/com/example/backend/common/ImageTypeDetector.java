package com.example.backend.common;

/**
 * 图片魔数检测：只依据文件头判断 JPG / PNG / WebP，不信任 Content-Type 与扩展名。
 */
public final class ImageTypeDetector {

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};

    private static final byte[] PNG_MAGIC =
            {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};

    private static final byte[] RIFF_MAGIC = {'R', 'I', 'F', 'F'};

    private static final byte[] WEBP_MAGIC = {'W', 'E', 'B', 'P'};

    private ImageTypeDetector() {
    }

    public static ImageType detect(byte[] header) {
        if (header == null) {
            return null;
        }
        if (matches(header, 0, JPEG_MAGIC)) {
            return new ImageType("jpg", "image/jpeg");
        }
        if (matches(header, 0, PNG_MAGIC)) {
            return new ImageType("png", "image/png");
        }
        if (matches(header, 0, RIFF_MAGIC) && matches(header, 8, WEBP_MAGIC)) {
            return new ImageType("webp", "image/webp");
        }
        return null;
    }

    private static boolean matches(byte[] header, int offset, byte[] magic) {
        if (header.length < offset + magic.length) {
            return false;
        }
        for (int index = 0; index < magic.length; index += 1) {
            if (header[offset + index] != magic[index]) {
                return false;
            }
        }
        return true;
    }

    /**
     * 图片类型：扩展名与真实 Content-Type。
     */
    public record ImageType(String extension, String contentType) {
    }
}
