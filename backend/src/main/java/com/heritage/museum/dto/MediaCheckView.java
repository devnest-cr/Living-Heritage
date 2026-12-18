package com.heritage.museum.dto;

import java.util.List;

/**
 * 上传前检测结果。exists 为 true 时直接使用 media（秒传）；
 * 否则按 chunkSize 切片，只上传 uploadedChunks 里没有的序号（断点续传）。
 */
public record MediaCheckView(boolean exists, MediaView media, int chunkSize, int totalChunks,
        List<Integer> uploadedChunks) {

    public static MediaCheckView hit(MediaView media, int chunkSize, int totalChunks) {
        return new MediaCheckView(true, media, chunkSize, totalChunks, List.of());
    }

    public static MediaCheckView miss(int chunkSize, int totalChunks, List<Integer> uploadedChunks) {
        return new MediaCheckView(false, null, chunkSize, totalChunks, uploadedChunks);
    }
}
