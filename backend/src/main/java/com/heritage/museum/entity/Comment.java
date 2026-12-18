package com.heritage.museum.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 内容评论。content 是纯文本（已用 HtmlSanitizer.plainText 去掉标签），前端按文本渲染。
 * 用 (contentType, targetId) 指向展品/传承人/展览。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "content_comment", indexes = {
        @Index(name = "idx_comment_target", columnList = "content_type, target_id, status, created_at"),
        @Index(name = "idx_comment_user_created", columnList = "user_id, created_at")
})
public class Comment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false, length = 16, updatable = false)
    private ContentType contentType;

    @Column(name = "target_id", nullable = false, updatable = false)
    private Long targetId;

    @Column(nullable = false, length = 500, updatable = false)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private CommentStatus status = CommentStatus.VISIBLE;

    @Column(name = "hidden_reason", length = 200)
    private String hiddenReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hidden_by")
    private User hiddenBy;

    @Column(name = "hidden_at")
    private LocalDateTime hiddenAt;
}
