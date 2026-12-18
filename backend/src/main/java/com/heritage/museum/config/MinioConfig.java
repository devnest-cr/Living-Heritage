package com.heritage.museum.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.minio.MinioClient;

@Configuration
@EnableConfigurationProperties(MinioProperties.class)
public class MinioConfig {

    @Bean
    public MinioClient minioClient(MinioProperties props) {
        if (isBlank(props.accessKey()) || isBlank(props.secretKey())) {
            throw new IllegalStateException(
                    "未读取到 MinIO 账号密码：请确认 implement/.env 中有 MINIO_ROOT_USER 和 MINIO_ROOT_PASSWORD，"
                            + "并从 backend 目录启动后端");
        }
        if (isBlank(props.bucket())) {
            throw new IllegalStateException("未配置 app.minio.bucket");
        }
        return MinioClient.builder()
                .endpoint(props.endpoint())
                .credentials(props.accessKey(), props.secretKey())
                .build();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
