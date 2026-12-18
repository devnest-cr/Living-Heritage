package com.heritage.museum.entity;

import java.time.LocalDateTime;

/**
 * 可审核内容（展品、传承人、展览）的公共部分，审核模块只依赖这个接口。
 * 实体上 Lombok 生成的 getter/setter 即可满足，不需要额外实现。
 */
public interface AuditableContent {

    Long getId();

    /** 审核列表和日志里展示的名称 */
    String getName();

    ContentStatus getStatus();

    void setStatus(ContentStatus status);

    User getCreator();

    LocalDateTime getPublishedAt();

    void setPublishedAt(LocalDateTime publishedAt);

    /** 乐观锁版本号 */
    int getVersion();

    LocalDateTime getUpdatedAt();
}
