package com.heritage.museum.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 注册上传配置，并开启定时任务（清理孤儿媒体文件和过期分片）。 */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(UploadProperties.class)
public class UploadConfig {
}
