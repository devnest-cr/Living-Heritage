package com.heritage.museum.dto;

import java.time.LocalDateTime;

import com.heritage.museum.entity.Comment;
import com.heritage.museum.entity.User;

/** 前台评论。userId 供前端判断是否显示「删除」（和当前登录用户比较）。content 为纯文本。 */
public record CommentView(Long id, Long userId, String nickname, String content, LocalDateTime createdAt) {

    public static CommentView from(Comment c) {
        User u = c.getUser();
        return new CommentView(c.getId(), u.getId(), u.getNickname(), c.getContent(), c.getCreatedAt());
    }
}
