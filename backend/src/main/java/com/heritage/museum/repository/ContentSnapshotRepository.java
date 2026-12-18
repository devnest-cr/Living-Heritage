package com.heritage.museum.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.heritage.museum.entity.ContentSnapshot;
import com.heritage.museum.entity.ContentType;

public interface ContentSnapshotRepository extends JpaRepository<ContentSnapshot, Long> {

    /** 最近一次审核通过时的快照。 */
    Optional<ContentSnapshot> findFirstByContentTypeAndContentIdOrderBySnapshotNoDesc(ContentType contentType,
            Long contentId);
}
