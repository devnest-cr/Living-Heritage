package com.heritage.museum.common;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;

/**
 * 富文本 XSS 清洗：在 Safelist.relaxed() 基础上放行视频标签，并保留相对链接
 * （编辑器插入的图片/视频地址是本站的 /api/media/... 相对路径）。
 * 不放行 style、class 和事件属性；javascript: 等协议会被去掉。
 */
public final class HtmlSanitizer {

    /** 只用于判断相对链接解析后的协议，不会写进输出 */
    private static final String BASE_URI = "https://heritage.local/";

    private static final Safelist SAFELIST = Safelist.relaxed()
            .addTags("video", "source", "figure", "figcaption", "hr", "s", "mark")
            .addAttributes("video", "src", "poster", "controls", "width", "height", "preload")
            .addAttributes("source", "src", "type")
            .addProtocols("video", "src", "http", "https")
            .addProtocols("video", "poster", "http", "https")
            .addProtocols("source", "src", "http", "https")
            .preserveRelativeLinks(true);

    private HtmlSanitizer() {
    }

    /** 清洗后的 HTML；输入为空时返回 null。 */
    public static String clean(String html) {
        if (html == null || html.isBlank()) {
            return null;
        }
        Document.OutputSettings output = new Document.OutputSettings().prettyPrint(false);
        String cleaned = Jsoup.clean(html, BASE_URI, SAFELIST, output).strip();
        return cleaned.isEmpty() ? null : cleaned;
    }

    /**
     * 转成纯文本（评论等用户输入）：去掉所有标签和控制字符，保留换行，连续空行压成一行。
     * 返回的是未转义的文本，前端必须按文本渲染（React 默认会转义），不能当 HTML 插入。
     * 输入为空或去掉标签后没有文字时返回 null。
     */
    public static String plainText(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String text = Jsoup.parseBodyFragment(input).body().wholeText()
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\t', ' ')
                .replaceAll("[\\p{Cntrl}&&[^\\n]]", "")
                .replaceAll("[ \\u00A0\\u3000]+\\n", "\n")
                .replaceAll("\\n{3,}", "\n\n")
                .strip();
        return text.isEmpty() ? null : text;
    }

    /** 是否有实际内容：有可见文字，或至少一张图片/一个视频。 */
    public static boolean hasContent(String html) {
        if (html == null || html.isBlank()) {
            return false;
        }
        Document doc = Jsoup.parseBodyFragment(html);
        return !doc.body().text().isBlank() || !doc.body().select("img, video").isEmpty();
    }
}
