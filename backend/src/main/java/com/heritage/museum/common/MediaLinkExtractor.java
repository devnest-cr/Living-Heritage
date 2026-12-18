package com.heritage.museum.common;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从 HTML 富文本中提取媒体文件引用。
 * 提取 src、href 等属性中的 /api/media/{id} 和 /api/media/{id}/stream、/api/media/{id}/thumbnail 链接。
 */
public class MediaLinkExtractor {

    /**
     * 匹配 /api/media/{id}、/api/media/{id}/stream、/api/media/{id}/thumbnail
     * 支持相对路径和绝对路径（带协议和域名）
     */
    private static final Pattern MEDIA_LINK_PATTERN = Pattern.compile(
            "(?:https?://[^/]+)?/api/media/(\\d+)(?:/(?:stream|thumbnail))?"
    );

    /**
     * 从 HTML 内容中提取所有引用的媒体文件 ID。
     *
     * @param html 富文本内容（可以为 null 或空）
     * @return 媒体文件 ID 集合（去重），如果没有引用则返回空集合
     */
    public static Set<Long> extractMediaIds(String html) {
        Set<Long> ids = new HashSet<>();
        if (html == null || html.isBlank()) {
            return ids;
        }

        Matcher matcher = MEDIA_LINK_PATTERN.matcher(html);
        while (matcher.find()) {
            try {
                Long id = Long.parseLong(matcher.group(1));
                ids.add(id);
            } catch (NumberFormatException e) {
                // 忽略无效的 ID
            }
        }
        return ids;
    }
}
