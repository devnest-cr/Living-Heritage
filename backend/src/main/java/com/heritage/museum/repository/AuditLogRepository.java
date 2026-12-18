package com.heritage.museum.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.heritage.museum.entity.AuditLog;
import com.heritage.museum.entity.ContentType;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long>, JpaSpecificationExecutor<AuditLog> {

    /** 列表一次性取出操作人，避免 N+1。 */
    @Override
    @EntityGraph(attributePaths = "operator")
    Page<AuditLog> findAll(Specification<AuditLog> spec, Pageable pageable);

    /** 某条内容的全部审核记录，最新的在前。 */
    @EntityGraph(attributePaths = "operator")
    List<AuditLog> findByContentTypeAndContentIdOrderByIdDesc(ContentType contentType, Long contentId);
}
