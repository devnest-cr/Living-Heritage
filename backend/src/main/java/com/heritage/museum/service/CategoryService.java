package com.heritage.museum.service;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.dto.AdminCategoryView;
import com.heritage.museum.dto.CategoryRequest;
import com.heritage.museum.dto.CategoryView;
import com.heritage.museum.entity.Category;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.CategoryRepository;
import com.heritage.museum.repository.HeritageItemRepository;
import com.heritage.museum.security.SecurityUtils;

/**
 * 分类字典。分类数量很少，不分页；已关联展品的分类只能停用，不能删除。
 */
@Service
public class CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryService.class);

    private final CategoryRepository categoryRepository;
    private final HeritageItemRepository itemRepository;

    public CategoryService(CategoryRepository categoryRepository, HeritageItemRepository itemRepository) {
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
    }

    /** 前台：只返回启用的分类。 */
    @Transactional(readOnly = true)
    public List<CategoryView> listEnabled() {
        return categoryRepository.findByEnabledTrueOrderBySortOrderAscIdAsc().stream()
                .map(CategoryView::from).toList();
    }

    /** 后台：全部分类。 */
    @Transactional(readOnly = true)
    public List<AdminCategoryView> listAll() {
        return categoryRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(AdminCategoryView::from).toList();
    }

    @Transactional
    public AdminCategoryView create(CategoryRequest req) {
        String name = req.name().strip();
        if (categoryRepository.existsByName(name)) {
            throw BusinessException.conflict("分类名称已存在");
        }
        Category c = new Category();
        apply(c, name, req);
        // 并发创建同名分类时由唯一索引兜底，GlobalExceptionHandler 返回 409
        categoryRepository.saveAndFlush(c);
        log.info("管理员 {} 新建了分类 {}", operator(), name);
        return AdminCategoryView.from(c);
    }

    @Transactional
    public AdminCategoryView update(Long id, CategoryRequest req) {
        Category c = load(id);
        String name = req.name().strip();
        if (categoryRepository.existsByNameAndIdNot(name, id)) {
            throw BusinessException.conflict("分类名称已存在");
        }
        apply(c, name, req);
        categoryRepository.saveAndFlush(c);
        log.info("管理员 {} 修改了分类 #{}：{}", operator(), id, name);
        return AdminCategoryView.from(c);
    }

    @Transactional
    public AdminCategoryView updateStatus(Long id, boolean enabled) {
        Category c = load(id);
        if (c.isEnabled() != enabled) {
            c.setEnabled(enabled);
            categoryRepository.saveAndFlush(c);
            log.info("管理员 {} {}了分类 {}", operator(), enabled ? "启用" : "停用", c.getName());
        }
        return AdminCategoryView.from(c);
    }

    @Transactional
    public void delete(Long id) {
        Category c = load(id);
        if (itemRepository.existsByCategoryId(id)) {
            throw BusinessException.conflict("该分类下还有展品，不能删除，可以改为停用");
        }
        categoryRepository.delete(c);
        log.info("管理员 {} 删除了分类 {}", operator(), c.getName());
    }

    private Category load(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> BusinessException.notFound("分类不存在"));
    }

    private static void apply(Category c, String name, CategoryRequest req) {
        c.setName(name);
        String desc = req.description() == null ? "" : req.description().strip();
        c.setDescription(desc.isEmpty() ? null : desc);
        c.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
    }

    private static String operator() {
        return SecurityUtils.current().username();
    }
}
