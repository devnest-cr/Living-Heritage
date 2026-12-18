package com.heritage.museum.service;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.HeritageItemRepository;

/**
 * 传承人、展览新增关联展品时使用：只能关联当前已发布的展品。
 * 发布过的展品不能删除（只能下架），所以关联表里不会出现指向已删除展品的记录；
 * 展品之后被下架时关联保留，前台按展品状态过滤。
 */
@Component
public class PublishedItemLoader {

    private final HeritageItemRepository itemRepository;

    public PublishedItemLoader(HeritageItemRepository itemRepository) {
        this.itemRepository = itemRepository;
    }

    /** 按 id 取出展品，返回 id → 展品（保持传入顺序）；有不存在或未发布的直接报错。 */
    public Map<Long, HeritageItem> load(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, HeritageItem> found = itemRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(HeritageItem::getId, Function.identity()));
        Map<Long, HeritageItem> result = new LinkedHashMap<>();
        for (Long id : ids) {
            HeritageItem item = found.get(id);
            if (item == null) {
                throw BusinessException.notFound("展品 #" + id + " 不存在");
            }
            if (item.getStatus() != ContentStatus.PUBLISHED) {
                throw BusinessException.badRequest("展品「" + item.getName() + "」未发布，只能关联已发布的展品");
            }
            result.put(id, item);
        }
        return result;
    }
}
