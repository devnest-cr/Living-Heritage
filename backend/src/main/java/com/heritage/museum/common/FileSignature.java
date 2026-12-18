package com.heritage.museum.common;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 按文件头的“魔数”判断真实类型，防止把脚本、HTML 等文件改个扩展名就传上来。
 */
public final class FileSignature {

    private static final int HEAD_SIZE = 16;

    private FileSignature() {
    }

    public static byte[] readHead(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return in.readNBytes(HEAD_SIZE);
        }
    }

    /** 文件头是否与扩展名（小写、不带点）相符。 */
    public static boolean matches(String ext, byte[] h) {
        if (ext == null || h == null) {
            return false;
        }
        return switch (ext) {
            case "jpg", "jpeg" -> at(h, 0, 0xFF, 0xD8, 0xFF);
            case "png" -> at(h, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A);
            case "gif" -> at(h, 0, 'G', 'I', 'F', '8');
            case "webp" -> at(h, 0, 'R', 'I', 'F', 'F') && at(h, 8, 'W', 'E', 'B', 'P');
            case "wav" -> at(h, 0, 'R', 'I', 'F', 'F') && at(h, 8, 'W', 'A', 'V', 'E');
            case "mp4", "m4a" -> at(h, 4, 'f', 't', 'y', 'p');
            case "webm" -> at(h, 0, 0x1A, 0x45, 0xDF, 0xA3);
            case "ogg" -> at(h, 0, 'O', 'g', 'g', 'S');
            // 带 ID3 标签，或直接以 MPEG 帧同步字开头
            case "mp3" -> at(h, 0, 'I', 'D', '3')
                    || (h.length >= 2 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xE0) == 0xE0);
            default -> false;
        };
    }

    private static boolean at(byte[] h, int offset, int... expected) {
        if (h.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((h[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }
}
