package com.heritage.museum.common;

import java.util.Locale;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * 分页与模糊查询的公共处理。
 */
public final class QueryHelper {

    public static final int MAX_PAGE_SIZE = 100;
    /** 用 ! 而不是反斜杠作 LIKE 转义符，避免 MySQL 字符串字面量里的反斜杠歧义 */
    public static final char LIKE_ESCAPE = '!';

    private QueryHelper() {
    }

    /** 对外 page 从 1 开始；size 限制在 1-100。 */
    public static Pageable pageable(int page, int size, Sort sort) {
        int pageIndex = Math.max(page, 1) - 1;
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        return PageRequest.of(pageIndex, pageSize, sort);
    }

    /**
     * 生成小写的 "%关键字%"，关键字里的 % 和 _ 按普通字符匹配；关键字为空时返回 null。
     * 配合 cb.like(cb.lower(expr), pattern, LIKE_ESCAPE) 使用。
     */
    public static String containsPattern(String keyword) {
        if (keyword == null) {
            return null;
        }
        String kw = keyword.strip().toLowerCase(Locale.ROOT);
        if (kw.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(kw.length() + 8).append('%');
        for (char c : kw.toCharArray()) {
            if (c == LIKE_ESCAPE || c == '%' || c == '_') {
                sb.append(LIKE_ESCAPE);
            }
            sb.append(c);
        }
        return sb.append('%').toString();
    }
}
