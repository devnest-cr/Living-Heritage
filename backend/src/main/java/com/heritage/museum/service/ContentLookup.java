package com.heritage.museum.service;

import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Component;

import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ExhibitionRepository;
import com.heritage.museum.repository.HeritageItemRepository;
import com.heritage.museum.repository.InheritorRepository;

/**
 * 按 (contentType, id) 查找展品/传承人/展览，供收藏、评论等通用功能使用。
 */
@Component
public class ContentLookup {

    private final Map<ContentType, JpaRepository<? extends AuditableContent, Long>> repos =
            new EnumMap<>(ContentType.class);

    public ContentLookup(HeritageItemRepository itemRepository, InheritorRepository inheritorRepository,
            ExhibitionRepository exhibitionRepository) {
        repos.put(ContentType.ITEM, itemRepository);
        repos.put(ContentType.INHERITOR, inheritorRepository);
        repos.put(ContentType.EXHIBITION, exhibitionRepository);
    }

    /** 取出已发布的内容；不存在或未发布时按 404 处理。 */
    public AuditableContent requirePublished(ContentType type, Long id) {
        Optional<? extends AuditableContent> found = repo(type).findById(id);
        return found.filter(c -> c.getStatus() == ContentStatus.PUBLISHED)
                .orElseThrow(() -> BusinessException.notFound(type.getLabel() + "不存在或未发布"));
    }

    /** 批量取出一页记录指向的内容（不论状态），每种类型查一次：类型 → (id → 内容)。 */
    public <T> Map<ContentType, Map<Long, AuditableContent>> resolve(Collection<T> rows,
            Function<T, ContentType> typeOf, Function<T, Long> idOf) {
        Map<ContentType, Set<Long>> ids = new EnumMap<>(ContentType.class);
        for (T row : rows) {
            ids.computeIfAbsent(typeOf.apply(row), k -> new HashSet<>()).add(idOf.apply(row));
        }
        Map<ContentType, Map<Long, AuditableContent>> result = new EnumMap<>(ContentType.class);
        ids.forEach((type, set) -> {
            Map<Long, AuditableContent> byId = new HashMap<>();
            for (AuditableContent c : repo(type).findAllById(set)) {
                byId.put(c.getId(), c);
            }
            result.put(type, byId);
        });
        return result;
    }

    /** 从 resolve 的结果里取一条，找不到返回 null。 */
    public static AuditableContent find(Map<ContentType, Map<Long, AuditableContent>> resolved,
            ContentType type, Long id) {
        Map<Long, AuditableContent> byId = resolved.get(type);
        return byId == null ? null : byId.get(id);
    }

    private JpaRepository<? extends AuditableContent, Long> repo(ContentType type) {
        return repos.get(type);
    }
}
