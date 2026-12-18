package com.heritage.museum.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import com.heritage.museum.config.MinioProperties;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.exception.StorageException;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.errors.ErrorResponseException;
import io.minio.errors.MinioException;

/**
 * MinIO 读写封装。桶是私有的，文件都经后端的 stream / thumbnail 接口转发，不对外暴露 MinIO 地址。
 */
@Service
public class MinioStorageService {

    private static final Logger log = LoggerFactory.getLogger(MinioStorageService.class);

    private final MinioClient client;
    private final String bucket;
    private volatile boolean bucketReady;

    public MinioStorageService(MinioClient client, MinioProperties props) {
        this.client = client;
        this.bucket = props.bucket();
    }

    /** 启动后尝试建桶；MinIO 还没起来时只打警告，第一次上传时再试。 */
    @EventListener(ApplicationReadyEvent.class)
    public void initBucket() {
        try {
            ensureBucket();
        } catch (RuntimeException e) {
            log.warn("MinIO 暂时不可用，首次上传时会重试建桶: {}", rootMessage(e));
        }
    }

    /** 上传本地文件。 */
    public void put(String key, Path file, long size, String contentType) {
        ensureBucket();
        try (InputStream in = Files.newInputStream(file)) {
            upload(key, in, size, contentType);
        } catch (IOException e) {
            throw new StorageException("读取待上传文件失败: " + file, e);
        }
    }

    /** 上传内存中的数据（缩略图）。 */
    public void put(String key, byte[] data, String contentType) {
        ensureBucket();
        upload(key, new ByteArrayInputStream(data), data.length, contentType);
    }

    /**
     * 读取对象。offset 从 0 开始；length 为 null 表示读到末尾。调用方负责关闭返回的流。
     */
    public InputStream get(String key, long offset, Long length) {
        GetObjectArgs.Builder b = GetObjectArgs.builder().bucket(bucket).object(key);
        if (offset > 0) {
            b = b.offset(offset);
        }
        if (length != null) {
            b = b.length(length);
        }
        try {
            return client.getObject(b.build());
        } catch (ErrorResponseException e) {
            if (e.errorResponse() != null && "NoSuchKey".equals(e.errorResponse().code())) {
                throw BusinessException.notFound("文件不存在");
            }
            throw new StorageException("读取文件失败: " + key, e);
        } catch (MinioException e) {
            throw new StorageException("读取文件失败: " + key, e);
        }
    }

    /** 删除对象；失败只记日志（对象残留不影响业务）。 */
    public void removeQuietly(String key) {
        if (key == null) {
            return;
        }
        try {
            client.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(key).build());
        } catch (MinioException | RuntimeException e) {
            log.warn("删除 MinIO 对象失败 {}: {}", key, e.getMessage());
        }
    }

    private void upload(String key, InputStream in, long size, String contentType) {
        try {
            client.putObject(PutObjectArgs.builder().bucket(bucket).object(key)
                    .stream(in, size, -1L)
                    .contentType(contentType)
                    .build());
        } catch (MinioException e) {
            throw new StorageException("上传文件到 MinIO 失败: " + key, e);
        }
    }

    private void ensureBucket() {
        if (bucketReady) {
            return;
        }
        synchronized (this) {
            if (bucketReady) {
                return;
            }
            try {
                if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
                    client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
                    log.info("已创建 MinIO 桶 {}", bucket);
                }
                bucketReady = true;
            } catch (MinioException e) {
                throw new StorageException("连接 MinIO 失败，请确认 docker 中的 MinIO 已启动", e);
            }
        }
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null && t.getCause() != t) {
            t = t.getCause();
        }
        return t.getClass().getSimpleName() + ": " + t.getMessage();
    }
}
