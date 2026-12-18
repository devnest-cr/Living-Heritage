package com.heritage.museum.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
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

import com.heritage.museum.entity.MediaFile;

public interface MediaFileRepository extends JpaRepository<MediaFile, Long>, JpaSpecificationExecutor<MediaFile> {

    Optional<MediaFile> findByMd5(String md5);

    /** 媒体库列表一次性取出上传人。 */
    @Override
    @EntityGraph(attributePaths = "uploader")
    Page<MediaFile> findAll(Specification<MediaFile> spec, Pageable pageable);

    /**
     * 引用数原子加一。不清空持久化上下文（clearAutomatically = false），
     * 否则同一事务里已加载的展品等实体会变成游离态。
     */
    @Modifying(flushAutomatically = true)
    @Query("update MediaFile m set m.refCount = m.refCount + 1 where m.id in :ids")
    int incrementRefCount(@Param("ids") Collection<Long> ids);

    /** 引用数原子减一，不会减到负数。 */
    @Modifying(flushAutomatically = true)
    @Query("update MediaFile m set m.refCount = m.refCount - 1 where m.id in :ids and m.refCount > 0")
    int decrementRefCount(@Param("ids") Collection<Long> ids);

    /** 清理候选：引用数为 0 且创建时间早于 before，每批最多 100 条。 */
    List<MediaFile> findTop100ByRefCountAndCreatedAtBeforeOrderByIdAsc(int refCount, LocalDateTime before);

    /** 删除前再按条件确认一次，避免和刚发生的关联操作冲突；返回 0 表示文件已被重新引用。 */
    @Modifying(flushAutomatically = true)
    @Query("delete from MediaFile m where m.id = :id and m.refCount = 0")
    int deleteIfUnreferenced(@Param("id") Long id);
}
