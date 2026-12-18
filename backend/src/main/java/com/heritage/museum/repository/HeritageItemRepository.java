package com.heritage.museum.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;

public interface HeritageItemRepository extends JpaRepository<HeritageItem, Long>,
        JpaSpecificationExecutor<HeritageItem> {

    /** 列表一次性取出分类和创建人，避免 N+1。实体图只作用于查询语句，不影响 count。 */
    @Override
    @EntityGraph(attributePaths = {"category", "creator"})
    Page<HeritageItem> findAll(Specification<HeritageItem> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"category", "creator"})
    Optional<HeritageItem> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = "category")
    Optional<HeritageItem> findByIdAndStatus(Long id, ContentStatus status);

    boolean existsByCategoryId(Long categoryId);

    /** 原子自增浏览量，只对指定状态生效；返回 0 表示不存在或状态不符。 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update HeritageItem i set i.viewCount = i.viewCount + 1 where i.id = :id and i.status = :status")
    int incrementViewCount(@Param("id") Long id, @Param("status") ContentStatus status);
}
