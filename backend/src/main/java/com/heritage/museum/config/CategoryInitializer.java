package com.heritage.museum.config;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.heritage.museum.entity.Category;
import com.heritage.museum.repository.CategoryRepository;

/**
 * 分类表为空时写入国家级非遗名录的十大门类。之后由管理员在后台维护。
 */
@Component
public class CategoryInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CategoryInitializer.class);

    private static final List<String> DEFAULT_CATEGORIES = List.of(
            "民间文学", "传统音乐", "传统舞蹈", "传统戏剧", "曲艺",
            "传统体育、游艺与杂技", "传统美术", "传统技艺", "传统医药", "民俗");

    private final CategoryRepository categoryRepository;

    public CategoryInitializer(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (categoryRepository.count() > 0) {
            log.debug("分类表已有数据，跳过初始化");
            return;
        }
        List<Category> list = new ArrayList<>();
        for (int i = 0; i < DEFAULT_CATEGORIES.size(); i++) {
            Category c = new Category();
            c.setName(DEFAULT_CATEGORIES.get(i));
            c.setSortOrder((i + 1) * 10);
            list.add(c);
        }
        categoryRepository.saveAll(list);
        log.info("已初始化 {} 个非遗门类", list.size());
    }
}
