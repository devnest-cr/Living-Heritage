package com.heritage.museum.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 上传配置，对应 application.yml 中的 app.upload.*。
 *
 * @param chunkDir 分片临时目录，每个文件一个以 MD5 命名的子目录，合并成功后删除
 */
@ConfigurationProperties(prefix = "app.upload")
public record UploadProperties(String chunkDir) {
}
