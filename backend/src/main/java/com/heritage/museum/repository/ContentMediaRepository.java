package com.heritage.museum.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.heritage.museum.entity.ContentMedia;
import com.heritage.museum.entity.ContentType;

public interface ContentMediaRepository extends JpaRepository<ContentMedia, Long> {

    /** 某个内容的全部关联（封面、图集、正文引用），连同文件元数据一起取出。 */
    @EntityGraph(attributePaths = "media")
    List<ContentMedia> findByContentTypeAndContentId(ContentType contentType, Long contentId);

    /** 列表页批量取封面，避免 N+1。 */
    @EntityGraph(attributePaths = "media")
    List<ContentMedia> findByContentTypeAndContentIdInAndCoverTrue(ContentType contentType, Collection<Long> contentIds);

    boolean existsByContentTypeAndContentIdAndCoverTrue(ContentType contentType, Long contentId);

    boolean existsByMediaId(Long mediaId);

    /** 删除某个内容的所有媒体关联 */
    @Modifying
    @Query("delete from ContentMedia cm where cm.contentType = :type and cm.contentId = :id")
    int deleteByContentTypeAndContentId(@Param("type") ContentType contentType, @Param("id") Long contentId);

    /** 查询某个媒体文件被哪些内容使用 */
    List<ContentMedia> findByMediaId(Long mediaId);
}
