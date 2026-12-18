package com.heritage.museum.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MinIO 连接配置，对应 application.yml 中的 app.minio.*。
 * accessKey / secretKey 来自 implement/.env（与 docker compose 共用）。
 */
@ConfigurationProperties(prefix = "app.minio")
public record MinioProperties(String endpoint, String accessKey, String secretKey, String bucket) {
}
