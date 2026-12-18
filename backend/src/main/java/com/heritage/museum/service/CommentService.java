package com.heritage.museum.service;

import java.time.LocalDateTime;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.HtmlSanitizer;
import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.CommentRequest;
import com.heritage.museum.dto.CommentView;
import com.heritage.museum.dto.MyCommentView;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.Comment;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.CommentRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

/**
 * 前台评论：查看（公开）、发表、我的评论、删除自己的评论。
 * 评论只存纯文本，发表后直接显示；每人每分钟最多发 MAX_PER_MINUTE 条。
 */
@Service
public class CommentService {

    private static final Logger log = LoggerFactory.getLogger(CommentService.class);
    private static final String NOT_FOUND = "评论不存在";
    private static final int MAX_LENGTH = 500;
    private static final int MAX_PER_MINUTE = 5;

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final ContentLookup contentLookup;

    public CommentService(CommentRepository commentRepository, UserRepository userRepository,
            ContentLookup contentLookup) {
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.contentLookup = contentLookup;
    }

    /** 某个已发布内容下显示中的评论，最新的在前。 */
    @Transactional(readOnly = true)
    public PageResult<CommentView> list(ContentType type, Long targetId, int page, int size) {
        contentLookup.requirePublished(type, targetId);
        Sort order = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return PageResult.of(
                commentRepository.findByContentTypeAndTargetIdAndStatus(type, targetId, CommentStatus.VISIBLE,
                        QueryHelper.pageable(page, size, order)),
                CommentView::from);
    }

    @Transactional
    public CommentView post(CommentRequest req) {
        CurrentUser me = SecurityUtils.current();
        contentLookup.requirePublished(req.type(), req.targetId());
        String content = HtmlSanitizer.plainText(req.content());
        if (content == null) {
            throw BusinessException.badRequest("请输入评论内容");
        }
        if (content.length() > MAX_LENGTH) {
            throw BusinessException.badRequest("评论最多 " + MAX_LENGTH + " 个字符");
        }
        LocalDateTime now = LocalDateTime.now();
        if (commentRepository.countByUserIdAndCreatedAtAfter(me.id(), now.minusMinutes(1)) >= MAX_PER_MINUTE) {
            throw new BusinessException(429, "评论太频繁，请稍后再试");
        }
        Comment c = new Comment();
        c.setUser(userRepository.getReferenceById(me.id()));
        c.setContentType(req.type());
        c.setTargetId(req.targetId());
        c.setContent(content);
        c.setStatus(CommentStatus.VISIBLE);
        commentRepository.saveAndFlush(c);
        log.debug("{} 评论了{} #{}，评论 #{}", me.username(), req.type().getLabel(), req.targetId(), c.getId());
        return CommentView.from(c);
    }

    /** 我的评论（含已隐藏的），最新的在前。 */
    @Transactional(readOnly = true)
    public PageResult<MyCommentView> mine(int page, int size) {
        CurrentUser me = SecurityUtils.current();
        Sort order = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        Page<Comment> result = commentRepository.findByUserId(me.id(), QueryHelper.pageable(page, size, order));
        Map<ContentType, Map<Long, AuditableContent>> targets =
                contentLookup.resolve(result.getContent(), Comment::getContentType, Comment::getTargetId);
        return PageResult.of(result,
                c -> MyCommentView.from(c, ContentLookup.find(targets, c.getContentType(), c.getTargetId())));
    }

    /** 删除自己的评论；别人的按不存在处理。 */
    @Transactional
    public void deleteOwn(Long id) {
        CurrentUser me = SecurityUtils.current();
        Comment c = commentRepository.findWithUserById(id)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
        if (!c.getUser().getId().equals(me.id())) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        commentRepository.delete(c);
        log.debug("{} 删除了自己的评论 #{}", me.username(), id);
    }
}
