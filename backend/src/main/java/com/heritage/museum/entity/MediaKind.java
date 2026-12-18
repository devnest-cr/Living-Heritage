package com.heritage.museum.entity;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * 媒体类型。按扩展名识别，Content-Type 由服务端根据扩展名决定，不信任客户端上报的值。
 */
public enum MediaKind {
    IMAGE("图片", "image", 20L * 1024 * 1024, Map.of(
            "jpg", "image/jpeg", "jpeg", "image/jpeg", "png", "image/png",
            "gif", "image/gif", "webp", "image/webp")),
    VIDEO("视频", "video", 2L * 1024 * 1024 * 1024, Map.of(
            "mp4", "video/mp4", "webm", "video/webm")),
    AUDIO("音频", "audio", 200L * 1024 * 1024, Map.of(
            "mp3", "audio/mpeg", "m4a", "audio/mp4", "ogg", "audio/ogg", "wav", "audio/wav"));

    private final String label;
    /** MinIO 对象路径的一级目录 */
    private final String dir;
    private final long maxSize;
    private final Map<String, String> contentTypes;

    MediaKind(String label, String dir, long maxSize, Map<String, String> contentTypes) {
        this.label = label;
        this.dir = dir;
        this.maxSize = maxSize;
        this.contentTypes = contentTypes;
    }

    public String getLabel() {
        return label;
    }

    public String getDir() {
        return dir;
    }

    public long getMaxSize() {
        return maxSize;
    }

    /** 扩展名对应的 Content-Type；扩展名不属于本类型时返回 null。 */
    public String contentTypeOf(String ext) {
        return ext == null ? null : contentTypes.get(ext);
    }

    /** 根据扩展名（小写、不带点）判断类型。 */
    public static Optional<MediaKind> ofExtension(String ext) {
        if (ext == null || ext.isEmpty()) {
            return Optional.empty();
        }
        return Arrays.stream(values()).filter(k -> k.contentTypes.containsKey(ext)).findFirst();
    }

    /** 取文件名的扩展名，统一转小写；没有扩展名时返回空串。 */
    public static String extensionOf(String filename) {
        if (filename == null) {
            return "";
        }
        int slash = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));
        String name = filename.substring(slash + 1);
        int dot = name.lastIndexOf('.');
        return dot < 0 || dot == name.length() - 1 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    /** 所有支持的扩展名，用于错误提示。 */
    public static String supportedExtensions() {
        StringBuilder sb = new StringBuilder();
        for (MediaKind k : values()) {
            if (!sb.isEmpty()) {
                sb.append("；");
            }
            sb.append(k.label).append("：").append(String.join("/", k.contentTypes.keySet().stream().sorted().toList()));
        }
        return sb.toString();
    }
}
