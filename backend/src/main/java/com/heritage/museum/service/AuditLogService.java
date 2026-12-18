package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.AuditLog;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.repository.AuditLogRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.criteria.Predicate;

/**
 * 审核日志的写入和查询。写入由内容 Service（提交、下架）和 AuditService（通过、驳回）在各自事务内调用，
 * 状态修改和日志要么一起成功，要么一起回滚。
 */
@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    public AuditLogService(AuditLogRepository auditLogRepository, UserRepository userRepository) {
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
    }

    /** 记录一次操作。调用前内容已切换到新状态并保存，toStatus 和 contentVersion 取自内容当前值。 */
    @Transactional
    public void record(ContentType type, AuditableContent content, AuditAction action, ContentStatus from,
            String reason) {
        AuditLog l = new AuditLog();
        l.setContentType(type);
        l.setContentId(content.getId());
        l.setContentName(content.getName());
        l.setAction(action);
        l.setFromStatus(from);
        l.setToStatus(content.getStatus());
        l.setReason(trimToNull(reason));
        l.setContentVersion(content.getVersion());
        l.setOperator(userRepository.getReferenceById(SecurityUtils.current().id()));
        auditLogRepository.save(l);
    }

    /** 某条内容的审核记录，最新的在前。调用方负责可见性校验。 */
    @Transactional(readOnly = true)
    public List<AuditLogView> history(ContentType type, Long contentId) {
        return auditLogRepository.findByContentTypeAndContentIdOrderByIdDesc(type, contentId).stream()
                .map(AuditLogView::from)
                .toList();
    }

    /** 审核员/管理员查看全部日志。 */
    @Transactional(readOnly = true)
    public PageResult<AuditLogView> list(ContentType type, Long contentId, AuditAction action, int page, int size) {
        Sort order = Sort.by(Sort.Order.desc("id"));
        return PageResult.of(
                auditLogRepository.findAll(filter(type, contentId, action), QueryHelper.pageable(page, size, order)),
                AuditLogView::from);
    }

    private static Specification<AuditLog> filter(ContentType type, Long contentId, AuditAction action) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (type != null) {
                predicates.add(cb.equal(root.get("contentType"), type));
            }
            if (contentId != null) {
                predicates.add(cb.equal(root.get("contentId"), contentId));
            }
            if (action != null) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }
}
