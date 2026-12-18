package com.heritage.museum.service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.Inheritor;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.InheritorRepository;

import jakarta.persistence.criteria.Predicate;

/** 传承人的审核接入。 */
@Component
public class InheritorAuditHandler implements AuditContentHandler {

    private final InheritorRepository inheritorRepository;

    public InheritorAuditHandler(InheritorRepository inheritorRepository) {
        this.inheritorRepository = inheritorRepository;
    }

    @Override
    public ContentType type() {
        return ContentType.INHERITOR;
    }

    @Override
    public AuditableContent load(Long id) {
        return inheritorRepository.findWithDetailsById(id)
                .orElseThrow(() -> BusinessException.notFound("传承人不存在"));
    }

    @Override
    public Page<AuditableContent> findPending(String keyword, Pageable pageable) {
        String pattern = QueryHelper.containsPattern(keyword);
        Specification<Inheritor> spec = (root, query, cb) -> {
            Predicate p = cb.equal(root.get("status"), ContentStatus.PENDING);
            if (pattern != null) {
                p = cb.and(p, cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE));
            }
            return p;
        };
        return inheritorRepository.findAll(spec, pageable).map(AuditableContent.class::cast);
    }

    @Override
    public Map<String, String> snapshotFields(AuditableContent content) {
        Inheritor p = (Inheritor) content;
        Map<String, String> m = new LinkedHashMap<>();
        m.put("姓名", p.getName());
        m.put("级别", p.getLevel() == null ? null : p.getLevel().getLabel());
        m.put("地区", p.getRegion());
        m.put("出生年份", p.getBirthYear() == null ? null : String.valueOf(p.getBirthYear()));
        m.put("简介", p.getSummary());
        m.put("生平", p.getContent());
        // 按 id 排序，保证快照和当前值的顺序一致，不会因为加载顺序不同被当成改动
        m.put("关联展品", p.getItems().isEmpty() ? null
                : p.getItems().stream()
                        .sorted(Comparator.comparing(HeritageItem::getId))
                        .map(HeritageItem::getName)
                        .collect(Collectors.joining("、")));
        return m;
    }

    @Override
    public void save(AuditableContent content) {
        inheritorRepository.saveAndFlush((Inheritor) content);
    }
}
