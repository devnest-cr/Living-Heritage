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
import com.heritage.museum.entity.Exhibition;

public interface ExhibitionRepository extends JpaRepository<Exhibition, Long>, JpaSpecificationExecutor<Exhibition> {

    /** 列表一次性取出创建人，避免 N+1。展品编排是集合，分页查询里不抓取。 */
    @Override
    @EntityGraph(attributePaths = "creator")
    Page<Exhibition> findAll(Specification<Exhibition> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"creator", "items", "items.item"})
    Optional<Exhibition> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"items", "items.item"})
    Optional<Exhibition> findByIdAndStatus(Long id, ContentStatus status);

    /** 原子自增浏览量，只对指定状态生效；返回 0 表示不存在或状态不符。 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Exhibition e set e.viewCount = e.viewCount + 1 where e.id = :id and e.status = :status")
    int incrementViewCount(@Param("id") Long id, @Param("status") ContentStatus status);
}
