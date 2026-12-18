package com.heritage.museum.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.Exhibition;
import com.heritage.museum.entity.ExhibitionItem;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ExhibitionRepository;

import jakarta.persistence.criteria.Predicate;

/** 专题展览的审核接入。 */
@Component
public class ExhibitionAuditHandler implements AuditContentHandler {

    private final ExhibitionRepository exhibitionRepository;

    public ExhibitionAuditHandler(ExhibitionRepository exhibitionRepository) {
        this.exhibitionRepository = exhibitionRepository;
    }

    @Override
    public ContentType type() {
        return ContentType.EXHIBITION;
    }

    @Override
    public AuditableContent load(Long id) {
        return exhibitionRepository.findWithDetailsById(id)
                .orElseThrow(() -> BusinessException.notFound("展览不存在"));
    }

    @Override
    public Page<AuditableContent> findPending(String keyword, Pageable pageable) {
        String pattern = QueryHelper.containsPattern(keyword);
        Specification<Exhibition> spec = (root, query, cb) -> {
            Predicate p = cb.equal(root.get("status"), ContentStatus.PENDING);
            if (pattern != null) {
                p = cb.and(p, cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE));
            }
            return p;
        };
        return exhibitionRepository.findAll(spec, pageable).map(AuditableContent.class::cast);
    }

    @Override
    public Map<String, String> snapshotFields(AuditableContent content) {
        Exhibition e = (Exhibition) content;
        Map<String, String> m = new LinkedHashMap<>();
        m.put("名称", e.getName());
        m.put("副标题", e.getSubtitle());
        m.put("简介", e.getSummary());
        m.put("展期", period(e));
        m.put("正文", e.getContent());
        m.put("展品", stops(e.getItems()));
        return m;
    }

    @Override
    public void save(AuditableContent content) {
        exhibitionRepository.saveAndFlush((Exhibition) content);
    }

    private static String period(Exhibition e) {
        if (e.getStartDate() == null && e.getEndDate() == null) {
            return null;
        }
        return Objects.toString(e.getStartDate(), "未定") + " 至 " + Objects.toString(e.getEndDate(), "长期");
    }

    /** 每行一个展品：「序号. 名称（解说）」，顺序或解说有变动都能在对比里看出来。 */
    private static String stops(List<ExhibitionItem> items) {
        if (items.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        int no = 1;
        for (ExhibitionItem ei : items) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(no++).append(". ").append(ei.getItem().getName());
            if (ei.getNote() != null) {
                sb.append("（").append(ei.getNote()).append("）");
            }
        }
        return sb.toString();
    }
}
