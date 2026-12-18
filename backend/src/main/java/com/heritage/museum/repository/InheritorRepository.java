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
import com.heritage.museum.entity.Inheritor;

public interface InheritorRepository extends JpaRepository<Inheritor, Long>, JpaSpecificationExecutor<Inheritor> {

    /** 列表一次性取出创建人，避免 N+1。关联展品是集合，分页查询里不抓取。 */
    @Override
    @EntityGraph(attributePaths = "creator")
    Page<Inheritor> findAll(Specification<Inheritor> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"creator", "items"})
    Optional<Inheritor> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = "items")
    Optional<Inheritor> findByIdAndStatus(Long id, ContentStatus status);

    /** 原子自增浏览量，只对指定状态生效；返回 0 表示不存在或状态不符。 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Inheritor i set i.viewCount = i.viewCount + 1 where i.id = :id and i.status = :status")
    int incrementViewCount(@Param("id") Long id, @Param("status") ContentStatus status);
}
