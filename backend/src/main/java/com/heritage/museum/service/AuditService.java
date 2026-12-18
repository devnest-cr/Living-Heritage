package com.heritage.museum.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AuditDecisionRequest;
import com.heritage.museum.dto.AuditDetailView;
import com.heritage.museum.dto.AuditTaskView;
import com.heritage.museum.dto.FieldDiff;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentSnapshot;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.User;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ContentSnapshotRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.SecurityUtils;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 审核台：待审核列表、详情对比、通过、驳回。三类内容共用，按 ContentType 分发给对应的 AuditContentHandler。
 * 并发控制分两层：请求里的 version 必须等于当前版本（审核的就是看到的那一版）；
 * 两个审核员同时操作时，实体上的 @Version 让后提交的一方失败，由 GlobalExceptionHandler 返回 409。
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, String>> FIELDS_TYPE = new TypeReference<>() {
    };

    private final Map<ContentType, AuditContentHandler> handlers;
    private final ContentSnapshotRepository snapshotRepository;
    private final AuditLogService auditLogService;
    private final UserRepository userRepository;

    public AuditService(List<AuditContentHandler> handlerList, ContentSnapshotRepository snapshotRepository,
            AuditLogService auditLogService, UserRepository userRepository) {
        Map<ContentType, AuditContentHandler> map = new EnumMap<>(ContentType.class);
        for (AuditContentHandler h : handlerList) {
            if (map.put(h.type(), h) != null) {
                throw new IllegalStateException("重复注册的审核处理器：" + h.type());
            }
        }
        this.handlers = map;
        this.snapshotRepository = snapshotRepository;
        this.auditLogService = auditLogService;
        this.userRepository = userRepository;
    }

    /** 待审核列表，先提交的排在前面。 */
    @Transactional(readOnly = true)
    public PageResult<AuditTaskView> pending(ContentType type, String keyword, int page, int size) {
        Sort order = Sort.by(Sort.Order.asc("updatedAt"), Sort.Order.asc("id"));
        return PageResult.of(handler(type).findPending(keyword, QueryHelper.pageable(page, size, order)),
                c -> AuditTaskView.of(type, c));
    }

    @Transactional(readOnly = true)
    public AuditDetailView detail(ContentType type, Long id) {
        AuditContentHandler h = handler(type);
        return buildDetail(type, h, h.load(id));
    }

    /** 通过：待审核 → 已发布，生成新的版本快照。首次发布时写入发布时间，之后重新发布保留首次发布时间。 */
    @Transactional
    public AuditDetailView approve(ContentType type, Long id, AuditDecisionRequest req) {
        AuditContentHandler h = handler(type);
        AuditableContent c = h.load(id);
        checkPending(c, req.version());
        ContentStatus from = c.getStatus();
        transit(c, ContentStatus.PUBLISHED);
        if (c.getPublishedAt() == null) {
            c.setPublishedAt(LocalDateTime.now());
        }
        h.save(c);
        ContentSnapshot s = saveSnapshot(type, c, h.snapshotFields(c));
        auditLogService.record(type, c, AuditAction.APPROVE, from, req.reason());
        log.info("{} 审核通过了{} #{}，生成快照 #{}", operator(), type.getLabel(), id, s.getSnapshotNo());
        return buildDetail(type, h, c);
    }

    /** 驳回：待审核 → 已驳回，必须填写原因。编辑修改后回到草稿，再次提交。 */
    @Transactional
    public AuditDetailView reject(ContentType type, Long id, AuditDecisionRequest req) {
        String reason = trimToNull(req.reason());
        if (reason == null) {
            throw BusinessException.badRequest("驳回时请填写原因，方便编辑修改");
        }
        AuditContentHandler h = handler(type);
        AuditableContent c = h.load(id);
        checkPending(c, req.version());
        ContentStatus from = c.getStatus();
        transit(c, ContentStatus.REJECTED);
        h.save(c);
        auditLogService.record(type, c, AuditAction.REJECT, from, reason);
        log.info("{} 驳回了{} #{}，原因：{}", operator(), type.getLabel(), id, reason);
        return buildDetail(type, h, c);
    }

    private AuditContentHandler handler(ContentType type) {
        if (type == null) {
            throw BusinessException.badRequest("缺少内容类型");
        }
        AuditContentHandler h = handlers.get(type);
        if (h == null) {
            throw BusinessException.badRequest("暂不支持审核「" + type.getLabel() + "」");
        }
        return h;
    }

    private static void checkPending(AuditableContent c, Integer version) {
        if (c.getStatus() != ContentStatus.PENDING) {
            throw BusinessException.conflict("该内容当前状态为「" + c.getStatus().getLabel() + "」，不在待审核状态");
        }
        if (version == null) {
            throw BusinessException.badRequest("缺少 version 字段，请刷新后重试");
        }
        if (version.intValue() != c.getVersion()) {
            throw BusinessException.conflict("内容在你打开后已有变动，请刷新后重新审核");
        }
    }

    private static void transit(AuditableContent c, ContentStatus target) {
        c.getStatus().checkTransitTo(target);
        c.setStatus(target);
    }

    private ContentSnapshot saveSnapshot(ContentType type, AuditableContent c, Map<String, String> fields) {
        int next = snapshotRepository.findFirstByContentTypeAndContentIdOrderBySnapshotNoDesc(type, c.getId())
                .map(s -> s.getSnapshotNo() + 1)
                .orElse(1);
        ContentSnapshot s = new ContentSnapshot();
        s.setContentType(type);
        s.setContentId(c.getId());
        s.setSnapshotNo(next);
        s.setContentVersion(c.getVersion());
        s.setData(JSON.writeValueAsString(fields));
        s.setAuditor(userRepository.getReferenceById(SecurityUtils.current().id()));
        return snapshotRepository.saveAndFlush(s);
    }

    private AuditDetailView buildDetail(ContentType type, AuditContentHandler h, AuditableContent c) {
        Optional<ContentSnapshot> last =
                snapshotRepository.findFirstByContentTypeAndContentIdOrderBySnapshotNoDesc(type, c.getId());
        Map<String, String> before = last.map(s -> parse(s.getData())).orElse(Map.of());
        Map<String, String> after = h.snapshotFields(c);
        boolean hasSnapshot = last.isPresent();

        List<FieldDiff> fields = new ArrayList<>();
        for (Map.Entry<String, String> e : after.entrySet()) {
            String old = hasSnapshot ? before.get(e.getKey()) : null;
            boolean changed = hasSnapshot && !Objects.equals(old, e.getValue());
            fields.add(new FieldDiff(e.getKey(), old, e.getValue(), changed));
        }
        // 快照里有、当前已没有的字段（字段定义调整过）
        for (Map.Entry<String, String> e : before.entrySet()) {
            if (!after.containsKey(e.getKey())) {
                fields.add(new FieldDiff(e.getKey(), e.getValue(), null, true));
            }
        }

        User u = c.getCreator();
        return new AuditDetailView(type, type.getLabel(), c.getId(), c.getName(),
                c.getStatus(), c.getStatus().getLabel(), c.getVersion(),
                u.getId(), u.getNickname(), c.getUpdatedAt(), c.getPublishedAt(),
                last.map(ContentSnapshot::getSnapshotNo).orElse(null),
                last.map(ContentSnapshot::getCreatedAt).orElse(null),
                fields, auditLogService.history(type, c.getId()));
    }

    private static Map<String, String> parse(String json) {
        try {
            return JSON.readValue(json, FIELDS_TYPE);
        } catch (JacksonException e) {
            log.warn("版本快照解析失败：{}", e.getOriginalMessage());
            return Map.of();
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    private static String operator() {
        return SecurityUtils.current().username();
    }
}
