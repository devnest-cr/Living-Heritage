package com.heritage.museum.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateStatusRequest(@NotNull(message = "请指定启用状态") Boolean enabled) {
}
