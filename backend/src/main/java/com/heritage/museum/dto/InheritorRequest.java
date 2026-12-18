package com.heritage.museum.dto;

import java.util.List;

import com.heritage.museum.entity.HeritageLevel;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 新建/修改传承人（保存为草稿）。只有姓名必填，其余必填项在提交审核时统一校验。
 * itemIds 是关联展品的完整列表（覆盖式保存），新加入的展品必须已发布。
 * 修改时必须带上读取时的 version，用于发现并发修改。
 */
public record InheritorRequest(
        @NotBlank(message = "请输入传承人姓名")
        @Size(max = 50, message = "姓名最多 50 个字符")
        String name,

        HeritageLevel level,

        @Size(max = 32, message = "地区最多 32 个字符")
        String region,

        @Min(value = 1850, message = "出生年份不正确")
        @Max(value = 2100, message = "出生年份不正确")
        Integer birthYear,

        @Size(max = 500, message = "简介最多 500 个字符")
        String summary,

        @Size(max = 200000, message = "生平内容过长")
        String content,

        /** 封面图ID（必须是图片） */
        Long coverId,

        @Size(max = 50, message = "关联展品最多 50 个")
        List<@NotNull(message = "展品 id 不能为空") Long> itemIds,

        Integer version) {
}
