package com.heritage.museum.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.heritage.museum.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByEnabledTrueOrderBySortOrderAscIdAsc();

    List<Category> findAllByOrderBySortOrderAscIdAsc();

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);
}
