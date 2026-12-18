package com.heritage.museum.dto;

import com.heritage.museum.entity.Role;

import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(@NotNull(message = "请选择角色") Role role) {
}
