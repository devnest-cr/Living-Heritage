package com.heritage.museum.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AdminCommentView;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.Comment;
import com.heritage.museum.entity.CommentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.CommentRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.criteria.Predicate;

/** 后台评论管理（审核员/管理员）：查询、隐藏、恢复显示、删除。 */
@Service
public class AdminCommentService {

    private static final Logger log = LoggerFactory.getLogger(AdminCommentService.class);
    private static final String NOT_FOUND = "评论不存在";

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final ContentLookup contentLookup;

    public AdminCommentService(CommentRepository commentRepository, UserRepository userRepository,
            ContentLookup contentLookup) {
        this.commentRepository = commentRepository;
        this.userRepository = userRepository;
        this.contentLookup = contentLookup;
    }

    /** keyword 匹配评论内容或评论人昵称（模糊）。 */
    @Transactional(readOnly = true)
    public PageResult<AdminCommentView> list(ContentType type, Long targetId, CommentStatus status, String keyword,
            int page, int size) {
        Sort order = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        Page<Comment> result = commentRepository.findAll(filter(type, targetId, status, keyword),
                QueryHelper.pageable(page, size, order));
        Map<ContentType, Map<Long, AuditableContent>> targets =
                contentLookup.resolve(result.getContent(), Comment::getContentType, Comment::getTargetId);
        return PageResult.of(result,
                c -> AdminCommentView.from(c, ContentLookup.find(targets, c.getContentType(), c.getTargetId())));
    }

    @Transactional
    public AdminCommentView hide(Long id, String reason) {
        CurrentUser me = SecurityUtils.current();
        Comment c = load(id);
        if (c.getStatus() == CommentStatus.HIDDEN) {
            throw BusinessException.conflict("评论已经是隐藏状态");
        }
        c.setStatus(CommentStatus.HIDDEN);
        c.setHiddenReason(trimToNull(reason));
        c.setHiddenBy(userRepository.getReferenceById(me.id()));
        c.setHiddenAt(LocalDateTime.now());
        commentRepository.saveAndFlush(c);
        log.info("{} 隐藏了评论 #{}，原因：{}", me.username(), id,
                c.getHiddenReason() == null ? "（未填写）" : c.getHiddenReason());
        return view(c);
    }

    @Transactional
    public AdminCommentView show(Long id) {
        Comment c = load(id);
        if (c.getStatus() == CommentStatus.VISIBLE) {
            throw BusinessException.conflict("评论已经是显示状态");
        }
        c.setStatus(CommentStatus.VISIBLE);
        c.setHiddenReason(null);
        c.setHiddenBy(null);
        c.setHiddenAt(null);
        commentRepository.saveAndFlush(c);
        log.info("{} 恢复显示了评论 #{}", SecurityUtils.current().username(), id);
        return view(c);
    }

    @Transactional
    public void delete(Long id) {
        Comment c = load(id);
        commentRepository.delete(c);
        log.info("{} 删除了评论 #{}", SecurityUtils.current().username(), id);
    }

    private Comment load(Long id) {
        return commentRepository.findWithUserById(id).orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
    }

    private AdminCommentView view(Comment c) {
        Map<ContentType, Map<Long, AuditableContent>> targets =
                contentLookup.resolve(List.of(c), Comment::getContentType, Comment::getTargetId);
        return AdminCommentView.from(c, ContentLookup.find(targets, c.getContentType(), c.getTargetId()));
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    private static Specification<Comment> filter(ContentType type, Long targetId, CommentStatus status,
            String keyword) {
        String pattern = QueryHelper.containsPattern(keyword);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("contentType"), type));
            }
            if (targetId != null) {
                predicates.add(cb.equal(root.get("targetId"), targetId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (pattern != null) {
                predicates.add(cb.or(
                        cb.like(cb.lower(root.<String>get("content")), pattern, QueryHelper.LIKE_ESCAPE),
                        cb.like(cb.lower(root.get("user").<String>get("nickname")), pattern,
                                QueryHelper.LIKE_ESCAPE)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
