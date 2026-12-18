package com.heritage.museum.dto;

import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ExhibitionItem;
import com.heritage.museum.entity.HeritageItem;

/** 后台编辑页的展品编排项，带展品状态，方便编辑发现已下架的展品。 */
public record ExhibitionItemView(Long itemId, String name, ContentStatus status, String statusLabel,
        int sortOrder, String note) {

    public static ExhibitionItemView from(ExhibitionItem ei) {
        HeritageItem i = ei.getItem();
        return new ExhibitionItemView(i.getId(), i.getName(), i.getStatus(), i.getStatus().getLabel(),
                ei.getSortOrder(), ei.getNote());
    }
}
