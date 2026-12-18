package com.heritage.museum.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 审核通过 / 驳回请求。
 * version 是审核员打开详情时看到的版本号，内容在此之后有变动则拒绝操作（409），避免审核的不是看到的那一版。
 * 驳回时 reason 必填（Service 层校验），通过时可选。
 */
public record AuditDecisionRequest(
        @NotNull(message = "缺少 version 字段，请刷新后重试")
        Integer version,
        @Size(max = 200, message = "原因最多 200 个字符")
        String reason) {
}
