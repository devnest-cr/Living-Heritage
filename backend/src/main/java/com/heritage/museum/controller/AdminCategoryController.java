package com.heritage.museum.controller;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.heritage.museum.common.Result;
import com.heritage.museum.dto.AdminCategoryView;
import com.heritage.museum.dto.CategoryRequest;
import com.heritage.museum.dto.UpdateStatusRequest;
import com.heritage.museum.service.CategoryService;

import jakarta.validation.Valid;

/**
 * 系统管理 - 分类字典。路径规则已在 SecurityConfig 限定 ADMIN，这里再加一层方法级校验。
 */
@RestController
@RequestMapping("/api/admin/categories")
@PreAuthorize("hasRole('ADMIN')")
public class AdminCategoryController {

    private final CategoryService categoryService;

    public AdminCategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public Result<List<AdminCategoryView>> list() {
        return Result.ok(categoryService.listAll());
    }

    @PostMapping
    public Result<AdminCategoryView> create(@Valid @RequestBody CategoryRequest req) {
        return Result.ok(categoryService.create(req));
    }

    @PutMapping("/{id}")
    public Result<AdminCategoryView> update(@PathVariable("id") Long id, @Valid @RequestBody CategoryRequest req) {
        return Result.ok(categoryService.update(id, req));
    }

    @PutMapping("/{id}/status")
    public Result<AdminCategoryView> updateStatus(@PathVariable("id") Long id,
            @Valid @RequestBody UpdateStatusRequest req) {
        return Result.ok(categoryService.updateStatus(id, req.enabled()));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        categoryService.delete(id);
        return Result.ok();
    }
}
