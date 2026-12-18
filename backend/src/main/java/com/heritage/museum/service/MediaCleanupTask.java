package com.heritage.museum.service;

import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 媒体定时清理：
 * <ul>
 *   <li>引用数为 0 且超过保留期的媒体文件（上传后一直没被展品使用，或展品已改用其他文件）；</li>
 *   <li>长时间没有更新的分片目录（用户放弃了上传）。</li>
 * </ul>
 * 保留期是给“先上传、后保存展品”留出的时间，不能太短。
 * Spring 默认调度器是单线程，fixedDelay 保证上一次执行结束后才开始计时，两次执行不会重叠。
 *
 * <p>可选配置（均为 ISO-8601 时长，如 PT24H、PT30M）：
 * app.upload.orphan-retention、app.upload.chunk-max-age、
 * app.upload.cleanup-interval、app.upload.cleanup-initial-delay。
 */
@Component
public class MediaCleanupTask {

    private static final Logger log = LoggerFactory.getLogger(MediaCleanupTask.class);

    /** 与 MediaService.cleanOrphans 每批的查询上限一致。 */
    private static final int BATCH_SIZE = 100;
    /** 单次执行最多处理的批数，积压很多时分多次清完，避免长时间占用调度线程。 */
    private static final int MAX_BATCHES = 20;

    private final MediaService mediaService;
    private final Duration orphanRetention;
    private final Duration chunkMaxAge;

    public MediaCleanupTask(MediaService mediaService,
            @Value("${app.upload.orphan-retention:PT24H}") Duration orphanRetention,
            @Value("${app.upload.chunk-max-age:PT24H}") Duration chunkMaxAge) {
        this.mediaService = mediaService;
        this.orphanRetention = orphanRetention;
        this.chunkMaxAge = chunkMaxAge;
    }

    @Scheduled(initialDelayString = "${app.upload.cleanup-initial-delay:PT5M}",
            fixedDelayString = "${app.upload.cleanup-interval:PT1H}")
    public void run() {
        cleanOrphans();
        cleanStaleChunks();
    }

    void cleanOrphans() {
        int total = 0;
        try {
            for (int i = 0; i < MAX_BATCHES; i++) {
                int removed = mediaService.cleanOrphans(orphanRetention);
                total += removed;
                // 不满一批说明已清完，或剩下的都被跳过了（下次再试），不再继续
                if (removed < BATCH_SIZE) {
                    break;
                }
            }
        } catch (RuntimeException e) {
            // 如 MinIO / 数据库暂时不可用；吞掉异常，下个周期重试
            log.error("清理孤儿媒体文件失败（本次已清理 {} 个）", total, e);
            return;
        }
        if (total > 0) {
            log.info("已清理孤儿媒体文件 {} 个（保留期 {}）", total, orphanRetention);
        }
    }

    void cleanStaleChunks() {
        try {
            int removed = mediaService.cleanStaleChunks(chunkMaxAge);
            if (removed > 0) {
                log.info("已清理过期分片目录 {} 个（超过 {} 未更新）", removed, chunkMaxAge);
            }
        } catch (RuntimeException e) {
            log.error("清理过期分片目录失败", e);
        }
    }
}
