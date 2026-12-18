package com.heritage.museum.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.Favorite;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    boolean existsByUserIdAndContentTypeAndTargetId(Long userId, ContentType contentType, Long targetId);

    long countByContentTypeAndTargetId(ContentType contentType, Long targetId);

    Page<Favorite> findByUserId(Long userId, Pageable pageable);

    Page<Favorite> findByUserIdAndContentType(Long userId, ContentType contentType, Pageable pageable);

    /** 取消收藏，返回删除的行数（0 表示本来就没收藏）。 */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Favorite f where f.user.id = :userId and f.contentType = :type and f.targetId = :targetId")
    int deleteOne(@Param("userId") Long userId, @Param("type") ContentType type, @Param("targetId") Long targetId);
}
