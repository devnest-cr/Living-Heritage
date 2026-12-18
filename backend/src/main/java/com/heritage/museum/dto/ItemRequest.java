package com.heritage.museum.dto;

import java.util.List;

import com.heritage.museum.entity.HeritageLevel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 新建/修改展品（保存为草稿）。只有名称必填，其余必填项在提交审核时统一校验。
 * 修改时必须带上读取时的 version，用于发现并发修改。
 */
public record ItemRequest(
        @NotBlank(message = "请输入展品名称")
        @Size(max = 100, message = "展品名称最多 100 个字符")
        String name,

        Long categoryId,

        HeritageLevel level,

        @Size(max = 32, message = "地区最多 32 个字符")
        String region,

        @Size(max = 500, message = "简介最多 500 个字符")
        String summary,

        @Size(max = 200000, message = "详情内容过长")
        String content,

        /** 封面图ID（必须是图片） */
        Long coverId,

        /** 图集ID列表（按顺序展示） */
        @Size(max = 50, message = "图集最多 50 张图片")
        List<@NotNull(message = "图片 id 不能为空") Long> galleryIds,

        Integer version) {
}
