package com.heritage.museum.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.HeritageItemRepository;

import jakarta.persistence.criteria.Predicate;

/** 展品的审核接入。 */
@Component
public class ItemAuditHandler implements AuditContentHandler {

    private final HeritageItemRepository itemRepository;

    public ItemAuditHandler(HeritageItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    @Override
    public ContentType type() {
        return ContentType.ITEM;
    }

    @Override
    public AuditableContent load(Long id) {
        return itemRepository.findWithDetailsById(id)
                .orElseThrow(() -> BusinessException.notFound("展品不存在"));
    }

    @Override
    public Page<AuditableContent> findPending(String keyword, Pageable pageable) {
        String pattern = QueryHelper.containsPattern(keyword);
        Specification<HeritageItem> spec = (root, query, cb) -> {
            Predicate p = cb.equal(root.get("status"), ContentStatus.PENDING);
            if (pattern != null) {
                p = cb.and(p, cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE));
            }
            return p;
        };
        return itemRepository.findAll(spec, pageable).map(AuditableContent.class::cast);
    }

    @Override
    public Map<String, String> snapshotFields(AuditableContent content) {
        HeritageItem i = (HeritageItem) content;
        Map<String, String> m = new LinkedHashMap<>();
        m.put("名称", i.getName());
        m.put("分类", i.getCategory() == null ? null : i.getCategory().getName());
        m.put("级别", i.getLevel() == null ? null : i.getLevel().getLabel());
        m.put("地区", i.getRegion());
        m.put("简介", i.getSummary());
        m.put("详情", i.getContent());
        return m;
    }

    @Override
    public void save(AuditableContent content) {
        itemRepository.saveAndFlush((HeritageItem) content);
    }
}
