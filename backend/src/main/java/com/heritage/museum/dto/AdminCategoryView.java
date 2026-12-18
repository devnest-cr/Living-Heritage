package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.Category;

/** 后台分类管理返回的分类信息。 */
public record AdminCategoryView(Long id, String name, String description, int sortOrder, boolean enabled,
        LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static AdminCategoryView from(Category c) {
        return new AdminCategoryView(c.getId(), c.getName(), c.getDescription(), c.getSortOrder(),
                c.isEnabled(), c.getCreatedAt(), c.getUpdatedAt());
    }
}
