package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.Comment;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentType;

/** 我的评论，含被隐藏的评论及隐藏原因。 */
public record MyCommentView(Long id, ContentType type, String typeLabel, Long targetId, String targetName,
        String content, CommentStatus status, String statusLabel, String hiddenReason, LocalDateTime createdAt) {

    public static MyCommentView from(Comment c, AuditableContent target) {
        return new MyCommentView(c.getId(), c.getContentType(), c.getContentType().getLabel(), c.getTargetId(),
                target == null ? "（内容已删除）" : target.getName(),
                c.getContent(), c.getStatus(), c.getStatus().getLabel(), c.getHiddenReason(), c.getCreatedAt());
    }
}
