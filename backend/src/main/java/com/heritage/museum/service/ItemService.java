package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.ItemCardView;
import com.heritage.museum.dto.ItemDetailView;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.HeritageItemRepository;

import jakarta.persistence.criteria.Predicate;

/**
 * 前台展品浏览：只返回已发布的内容。
 */
@Service
public class ItemService {

    private static final String NOT_FOUND = "展品不存在或未发布";

    private final HeritageItemRepository itemRepository;

    public ItemService(HeritageItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    /** sort = latest（默认，按发布时间）或 popular（按浏览量）。 */
    @Transactional(readOnly = true)
    public PageResult<ItemCardView> list(Long categoryId, HeritageLevel level, String region, String keyword,
            String sort, int page, int size) {
        Sort order = "popular".equalsIgnoreCase(sort)
                ? Sort.by(Sort.Order.desc("viewCount"), Sort.Order.desc("id"))
                : Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.desc("id"));
        return PageResult.of(
                itemRepository.findAll(publishedFilter(categoryId, level, region, keyword),
                        QueryHelper.pageable(page, size, order)),
                ItemCardView::from);
    }

    /** 详情，浏览量 +1。 */
    @Transactional
    public ItemDetailView get(Long id) {
        if (itemRepository.incrementViewCount(id, ContentStatus.PUBLISHED) == 0) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        return itemRepository.findByIdAndStatus(id, ContentStatus.PUBLISHED)
                .map(ItemDetailView::from)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
    }

    private static Specification<HeritageItem> publishedFilter(Long categoryId, HeritageLevel level,
            String region, String keyword) {
        String pattern = QueryHelper.containsPattern(keyword);
        String rg = region == null ? "" : region.strip();
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), ContentStatus.PUBLISHED));
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (level != null) {
                predicates.add(cb.equal(root.get("level"), level));
            }
            if (!rg.isEmpty()) {
                predicates.add(cb.equal(root.get("region"), rg));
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
