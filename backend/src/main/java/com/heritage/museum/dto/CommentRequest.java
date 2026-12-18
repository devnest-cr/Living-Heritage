package com.heritage.museum.dto;

import com.heritage.museum.entity.ContentType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 发表评论：{ "type": "ITEM", "targetId": 1, "content": "..." }，内容按纯文本保存。 */
public record CommentRequest(
        @NotNull(message = "请指定内容类型")
        ContentType type,

        @NotNull(message = "请指定内容")
        Long targetId,

        @NotBlank(message = "请输入评论内容")
        @Size(max = 500, message = "评论最多 500 个字符")
        String content) {
}
