package com.heritage.museum.dto;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;

/** 后台编辑页里关联展品的简要信息，带状态，方便编辑发现已下架的展品。 */
public record RelatedItemView(Long id, String name, ContentStatus status, String statusLabel) {

    public static RelatedItemView from(HeritageItem i) {
        return new RelatedItemView(i.getId(), i.getName(), i.getStatus(), i.getStatus().getLabel());
    }
}
