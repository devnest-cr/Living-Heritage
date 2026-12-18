package com.heritage.museum.dto;


/**
 * @param token     JWT，前端放在 Authorization: Bearer 头中
 * @param expiresIn 有效期（秒）
 * @param user      当前用户信息，前端据此渲染菜单和路由权限
 */
public record LoginResponse(String token, long expiresIn, UserInfo user) {
}
