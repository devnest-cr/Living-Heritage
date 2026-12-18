package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.MediaLinkExtractor;
import com.heritage.museum.entity.ContentMedia;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.MediaFile;
import com.heritage.museum.entity.MediaKind;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ContentMediaRepository;
import com.heritage.museum.repository.MediaFileRepository;

/**
 * 内容与媒体文件的关联管理。
 * 维护 ContentMedia 关联表和 MediaFile.refCount 引用计数。
 */
@Service
public class ContentMediaService {

    private final ContentMediaRepository contentMediaRepository;
    private final MediaFileRepository mediaFileRepository;

    public ContentMediaService(ContentMediaRepository contentMediaRepository,
            MediaFileRepository mediaFileRepository) {
        this.contentMediaRepository = contentMediaRepository;
        this.mediaFileRepository = mediaFileRepository;
    }

    /**
     * 同步内容的媒体关联：封面、图集、富文本引用。
     * 计算需要新增和删除的关联，原子更新引用计数。
     *
     * @param contentType 内容类型
     * @param contentId 内容ID
     * @param coverId 封面图ID（null 表示无封面）
     * @param galleryIds 图集ID列表（null 或空表示无图集），按列表顺序排序
     * @param content 富文本内容（null 或空表示无富文本）
     */
    @Transactional
    public void syncMedia(ContentType contentType, Long contentId,
            Long coverId, List<Long> galleryIds, String content) {

        // 1. 验证封面必须是图片
        if (coverId != null) {
            MediaFile cover = mediaFileRepository.findById(coverId)
                    .orElseThrow(() -> BusinessException.badRequest("封面图不存在"));
            if (cover.getKind() != MediaKind.IMAGE) {
                throw BusinessException.badRequest("封面必须是图片");
            }
        }

        // 2. 收集所有需要关联的媒体ID
        Set<Long> allMediaIds = new HashSet<>();
        if (coverId != null) {
            allMediaIds.add(coverId);
        }
        if (galleryIds != null && !galleryIds.isEmpty()) {
            allMediaIds.addAll(galleryIds);
        }
        Set<Long> contentMediaIds = MediaLinkExtractor.extractMediaIds(content);
        allMediaIds.addAll(contentMediaIds);

        // 3. 查询现有关联
        List<ContentMedia> existingList = contentMediaRepository.findByContentTypeAndContentId(contentType, contentId);
        Map<Long, ContentMedia> existingMap = existingList.stream()
                .collect(Collectors.toMap(cm -> cm.getMedia().getId(), cm -> cm));
        Set<Long> existingMediaIds = existingMap.keySet();

        // 4. 计算差异
        Set<Long> toAdd = new HashSet<>(allMediaIds);
        toAdd.removeAll(existingMediaIds);

        Set<Long> toRemove = new HashSet<>(existingMediaIds);
        toRemove.removeAll(allMediaIds);

        Set<Long> toUpdate = new HashSet<>(allMediaIds);
        toUpdate.retainAll(existingMediaIds);

        // 5. 删除不再使用的关联
        if (!toRemove.isEmpty()) {
            List<ContentMedia> removing = toRemove.stream()
                    .map(existingMap::get)
                    .collect(Collectors.toList());
            contentMediaRepository.deleteAll(removing);
            mediaFileRepository.decrementRefCount(toRemove);
        }

        // 6. 新增关联
        if (!toAdd.isEmpty()) {
            List<MediaFile> mediaFiles = mediaFileRepository.findAllById(toAdd);
            if (mediaFiles.size() != toAdd.size()) {
                throw BusinessException.badRequest("部分媒体文件不存在");
            }
            Map<Long, MediaFile> mediaMap = mediaFiles.stream()
                    .collect(Collectors.toMap(MediaFile::getId, m -> m));

            List<ContentMedia> adding = new ArrayList<>();
            for (Long mediaId : toAdd) {
                ContentMedia cm = new ContentMedia(contentType, contentId, mediaMap.get(mediaId));
                adding.add(cm);
            }
            contentMediaRepository.saveAll(adding);
            contentMediaRepository.flush();
            mediaFileRepository.incrementRefCount(toAdd);

            // 将新增的也加入 existingMap，以便后续更新标记
            for (ContentMedia cm : adding) {
                existingMap.put(cm.getMedia().getId(), cm);
            }
        }

        // 7. 更新所有关联的标记（包括新增的和已存在的）
        for (Long mediaId : allMediaIds) {
            ContentMedia cm = existingMap.get(mediaId);
            if (cm == null) {
                continue; // 理论上不会发生
            }

            boolean isCover = coverId != null && coverId.equals(mediaId);
            Integer order = null;
            if (galleryIds != null) {
                int idx = galleryIds.indexOf(mediaId);
                if (idx >= 0) {
                    order = idx;
                }
            }
            boolean inContentFlag = contentMediaIds.contains(mediaId);

            cm.setCover(isCover);
            cm.setSortOrder(order);
            cm.setInContent(inContentFlag);
        }

        contentMediaRepository.flush();
    }

    /**
     * 删除某个内容的所有媒体关联，同时减少引用计数。
     * 用于删除内容时清理关联。
     */
    @Transactional
    public void deleteAllByContent(ContentType contentType, Long contentId) {
        List<ContentMedia> existing = contentMediaRepository.findByContentTypeAndContentId(contentType, contentId);
        if (existing.isEmpty()) {
            return;
        }
        Set<Long> mediaIds = existing.stream()
                .map(cm -> cm.getMedia().getId())
                .collect(Collectors.toSet());
        contentMediaRepository.deleteByContentTypeAndContentId(contentType, contentId);
        mediaFileRepository.decrementRefCount(mediaIds);
    }

    /**
     * 获取某个内容的媒体关联。
     */
    @Transactional(readOnly = true)
    public List<ContentMedia> getMediaByContent(ContentType contentType, Long contentId) {
        return contentMediaRepository.findByContentTypeAndContentId(contentType, contentId);
    }

    /**
     * 检查某个媒体文件是否被任何内容使用。
     */
    @Transactional(readOnly = true)
    public boolean isMediaInUse(Long mediaId) {
        return contentMediaRepository.existsByMediaId(mediaId);
    }

    /**
     * 获取使用某个媒体文件的内容列表。
     */
    @Transactional(readOnly = true)
    public List<ContentMedia> getContentsByMedia(Long mediaId) {
        return contentMediaRepository.findByMediaId(mediaId);
    }
}
