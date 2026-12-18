package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.MediaFile;
import com.heritage.museum.entity.MediaKind;

/**
 * 媒体文件信息。url / thumbnailUrl 是后端转发地址，前端直接放进 img、video、audio 标签。
 * thumbnailUrl 只有图片才有；没生成缩略图的图片，thumbnail 接口返回原图。
 */
public record MediaView(Long id, String originalName, MediaKind kind, String kindLabel, String contentType,
        long size, Integer width, Integer height, String url, String thumbnailUrl,
        int refCount, String uploaderName, LocalDateTime createdAt) {

    public static String streamPath(Long id) {
        return "/api/media/" + id + "/stream";
    }

    public static String thumbnailPath(Long id) {
        return "/api/media/" + id + "/thumbnail";
    }

    /** uploaderName 可为 null（上传人没有加载时，如秒传命中别人上传的文件）。 */
    public static MediaView from(MediaFile m, String uploaderName) {
        MediaKind kind = m.getKind();
        return new MediaView(m.getId(), m.getOriginalName(), kind, kind.getLabel(), m.getContentType(),
                m.getSize(), m.getWidth(), m.getHeight(),
                streamPath(m.getId()), kind == MediaKind.IMAGE ? thumbnailPath(m.getId()) : null,
                m.getRefCount(), uploaderName, m.getCreatedAt());
    }
}
