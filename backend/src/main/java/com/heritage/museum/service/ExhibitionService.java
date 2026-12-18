package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.ExhibitionCardView;
import com.heritage.museum.dto.ExhibitionDetailView;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.Exhibition;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ExhibitionRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * 前台专题展览浏览：只返回已发布的展览，展览中已下架的展品不展示。
 */
@Service
public class ExhibitionService {

    private static final String NOT_FOUND = "展览不存在或未发布";

    private final ExhibitionRepository exhibitionRepository;

    public ExhibitionService(ExhibitionRepository exhibitionRepository) {
        this.exhibitionRepository = exhibitionRepository;
    }

    /** sort = latest（默认，按发布时间）或 popular（按浏览量）。 */
    @Transactional(readOnly = true)
    public PageResult<ExhibitionCardView> list(String keyword, String sort, int page, int size) {
        Sort order = "popular".equalsIgnoreCase(sort)
                ? Sort.by(Sort.Order.desc("viewCount"), Sort.Order.desc("id"))
                : Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
        return PageResult.of(
                exhibitionRepository.findAll(publishedFilter(keyword), QueryHelper.pageable(page, size, order)),
                ExhibitionCardView::from);
    }

    /** 详情，浏览量 +1。 */
    @Transactional
    public ExhibitionDetailView get(Long id) {
        if (exhibitionRepository.incrementViewCount(id, ContentStatus.PUBLISHED) == 0) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        return exhibitionRepository.findByIdAndStatus(id, ContentStatus.PUBLISHED)
                .map(ExhibitionDetailView::from)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
    }

    private static Specification<Exhibition> publishedFilter(String keyword) {
        String pattern = QueryHelper.containsPattern(keyword);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ContentStatus.PUBLISHED));
            if (pattern != null) {
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE),
                        cb.like(cb.lower(root.<String>get("summary")), pattern, QueryHelper.LIKE_ESCAPE)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
