package com.heritage.museum.dto;

import jakarta.validation.constraints.Size;

/** 下架、驳回等操作附带的原因。 */
public record ReasonRequest(
        @Size(max = 200, message = "原因最多 200 个字符")
        String reason) {
}
