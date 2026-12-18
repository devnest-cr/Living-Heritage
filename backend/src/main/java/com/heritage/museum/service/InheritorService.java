package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.InheritorCardView;
import com.heritage.museum.dto.InheritorDetailView;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.Inheritor;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.InheritorRepository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;

/**
 * 前台传承人浏览：只返回已发布的内容。itemId 过滤用于展品详情页展示「相关传承人」。
 */
@Service
public class InheritorService {

    private static final String NOT_FOUND = "传承人不存在或未发布";

    private final InheritorRepository inheritorRepository;

    public InheritorService(InheritorRepository inheritorRepository) {
        this.inheritorRepository = inheritorRepository;
    }

    /** sort = latest（默认，按发布时间）或 popular（按浏览量）。 */
    @Transactional(readOnly = true)
    public PageResult<InheritorCardView> list(HeritageLevel level, String region, Long itemId, String keyword,
            String sort, int page, int size) {
        Sort order = "popular".equalsIgnoreCase(sort)
                ? Sort.by(Sort.Order.desc("viewCount"), Sort.Order.desc("id"))
                : Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
        return PageResult.of(
                inheritorRepository.findAll(publishedFilter(level, region, itemId, keyword),
                        QueryHelper.pageable(page, size, order)),
                InheritorCardView::from);
    }

    /** 详情，浏览量 +1。 */
    @Transactional
    public InheritorDetailView get(Long id) {
        if (inheritorRepository.incrementViewCount(id, ContentStatus.PUBLISHED) == 0) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        return inheritorRepository.findByIdAndStatus(id, ContentStatus.PUBLISHED)
                .map(InheritorDetailView::from)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
    }

    private static Specification<Inheritor> publishedFilter(HeritageLevel level, String region, Long itemId,
            String keyword) {
        String pattern = QueryHelper.containsPattern(keyword);
        String rg = region == null ? "" : region.strip();
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ContentStatus.PUBLISHED));
            if (level != null) {
                predicates.add(cb.equal(root.get("level"), level));
            }
            if (!rg.isEmpty()) {
                predicates.add(cb.equal(root.get("region"), rg));
            }
            if (itemId != null) {
                // 一个传承人和一个展品之间只有一行关联，内连接不会产生重复行
                Join<Inheritor, HeritageItem> items = root.join("items");
                predicates.add(cb.equal(items.get("id"), itemId));
            }
            if (pattern != null) {
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE),
                        cb.like(cb.lower(root.<String>get("summary")), pattern, QueryHelper.LIKE_ESCAPE)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
