package com.heritage.museum.exception;

/**
 * 文件存储（MinIO、本地分片目录）出错。由 GlobalExceptionHandler 转成 503，详细原因只写日志。
 */
public class StorageException extends RuntimeException {

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
