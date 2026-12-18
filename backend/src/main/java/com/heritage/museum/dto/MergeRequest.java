package com.heritage.museum.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** 合并分片请求。分片数由服务端根据 size 计算，不信任客户端。 */
public record MergeRequest(
        @NotBlank(message = "缺少文件 MD5")
        @Pattern(regexp = "^[0-9a-fA-F]{32}$", message = "文件 MD5 格式不正确")
        String md5,

        @NotBlank(message = "缺少文件名")
        @Size(max = 255, message = "文件名不能超过 255 个字符")
        String filename,

        @NotNull(message = "缺少文件大小")
        @Positive(message = "文件大小必须大于 0")
        Long size) {
}
