package com.heritage.museum.common;

/**
 * 统一返回格式：{ code, message, data }
 * code = 0 表示成功，其余为错误码（与 HTTP 状态码保持一致）。
 */
public record Result<T>(int code, String message, T data) {

    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "success", data);
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}
