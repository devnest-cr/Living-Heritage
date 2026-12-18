package com.heritage.museum.dto;

import com.heritage.museum.entity.Category;

/** 前台分类（只包含启用的分类）。 */
public record CategoryView(Long id, String name, String description, int sortOrder) {

    public static CategoryView from(Category c) {
        return new CategoryView(c.getId(), c.getName(), c.getDescription(), c.getSortOrder());
    }
}
