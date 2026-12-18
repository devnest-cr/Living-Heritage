package com.heritage.museum.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 新建/修改专题展览（保存为草稿）。只有名称必填，其余必填项在提交审核时统一校验。
 * items 是完整的展品编排（覆盖式保存），按列表顺序展出；新加入的展品必须已发布。
 * 修改时必须带上读取时的 version，用于发现并发修改。
 */
public record ExhibitionRequest(
        @NotBlank(message = "请输入展览名称")
        @Size(max = 100, message = "展览名称最多 100 个字符")
        String name,

        @Size(max = 100, message = "副标题最多 100 个字符")
        String subtitle,

        @Size(max = 500, message = "简介最多 500 个字符")
        String summary,

        @Size(max = 200000, message = "正文内容过长")
        String content,

        /** 封面图ID（必须是图片） */
        Long coverId,

        LocalDate startDate,

        LocalDate endDate,

        @Size(max = 100, message = "一个展览最多 100 件展品")
        List<@Valid ExhibitionItemRequest> items,

        Integer version) {
}
