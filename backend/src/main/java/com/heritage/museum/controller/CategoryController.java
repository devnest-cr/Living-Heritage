package com.heritage.museum.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.Result;
import com.heritage.museum.dto.CategoryView;
import com.heritage.museum.service.CategoryService;

/**
 * 前台分类，公开访问。
 */
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public Result<List<CategoryView>> list() {
        return Result.ok(categoryService.listEnabled());
    }
}
