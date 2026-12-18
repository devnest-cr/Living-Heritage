package com.heritage.museum.service;

import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentType;

/**
 * 审核模块访问某一类内容的入口。每类内容（展品、传承人、展览）提供一个实现并注册为 Spring Bean，
 * AuditService 按 type() 分发，审核流程本身不关心具体实体。
 */
public interface AuditContentHandler {

    ContentType type();

    /** 按 id 加载内容（需带出创建人），不存在时抛 404。审核员和管理员可以看到全部内容。 */
    AuditableContent load(Long id);

    /** 待审核列表；keyword 为空时不过滤。 */
    Page<AuditableContent> findPending(String keyword, Pageable pageable);

    /** 参与快照和对比的字段：标签 → 文本值，需保持展示顺序（如 LinkedHashMap），值可以为 null。 */
    Map<String, String> snapshotFields(AuditableContent content);

    /** 保存并立即 flush，让 @Version 乐观锁冲突在当前方法内暴露。 */
    void save(AuditableContent content);
}
