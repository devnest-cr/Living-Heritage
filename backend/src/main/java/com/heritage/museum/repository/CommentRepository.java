package com.heritage.museum.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.heritage.museum.entity.Comment;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentType;

public interface CommentRepository extends JpaRepository<Comment, Long>, JpaSpecificationExecutor<Comment> {

    /** 后台列表：一次性取出评论人和隐藏操作人，避免 N+1。 */
    @Override
    @EntityGraph(attributePaths = {"user", "hiddenBy"})
    Page<Comment> findAll(Specification<Comment> spec, Pageable pageable);

    /** 前台评论列表。 */
    @EntityGraph(attributePaths = "user")
    Page<Comment> findByContentTypeAndTargetIdAndStatus(ContentType contentType, Long targetId,
            CommentStatus status, Pageable pageable);

    Page<Comment> findByUserId(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Optional<Comment> findWithUserById(Long id);

    /** 用于限制发评论的频率。 */
    long countByUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);
}
