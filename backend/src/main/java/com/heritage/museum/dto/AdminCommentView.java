package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.Comment;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.User;

/** 后台评论管理列表。 */
public record AdminCommentView(Long id, ContentType type, String typeLabel, Long targetId, String targetName,
        Long userId, String username, String nickname, String content,
        CommentStatus status, String statusLabel, String hiddenReason, String hiddenByName, LocalDateTime hiddenAt,
        LocalDateTime createdAt) {

    public static AdminCommentView from(Comment c, AuditableContent target) {
        User u = c.getUser();
        User h = c.getHiddenBy();
        return new AdminCommentView(c.getId(), c.getContentType(), c.getContentType().getLabel(), c.getTargetId(),
                target == null ? "（内容已删除）" : target.getName(),
                u.getId(), u.getUsername(), u.getNickname(), c.getContent(),
                c.getStatus(), c.getStatus().getLabel(), c.getHiddenReason(), h == null ? null : h.getNickname(),
                c.getHiddenAt(), c.getCreatedAt());
    }
}
