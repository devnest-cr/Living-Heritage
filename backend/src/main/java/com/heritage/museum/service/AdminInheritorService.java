package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.HtmlSanitizer;
import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AdminInheritorDetail;
import com.heritage.museum.dto.AdminInheritorView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.InheritorRequest;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.HeritageLevel;
import com.heritage.museum.entity.Inheritor;
import com.heritage.museum.entity.Role;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.InheritorRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.criteria.Predicate;

/**
 * 后台传承人管理，权限和流程与展品一致（见 AdminItemService）：
 * 编辑只能看到和修改自己创建的传承人（别人的返回 404），审核员和管理员可以看到全部并执行下架。
 * 状态修改统一走 transit()，按 ContentStatus 的转移规则校验。
 */
@Service
public class AdminInheritorService {

    private static final Logger log = LoggerFactory.getLogger(AdminInheritorService.class);
    private static final String NOT_FOUND = "传承人不存在";

    private final InheritorRepository inheritorRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final PublishedItemLoader itemLoader;
    private final ContentMediaService contentMediaService;

    public AdminInheritorService(InheritorRepository inheritorRepository, UserRepository userRepository,
            AuditLogService auditLogService, PublishedItemLoader itemLoader,
            ContentMediaService contentMediaService) {
        this.inheritorRepository = inheritorRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.itemLoader = itemLoader;
        this.contentMediaService = contentMediaService;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminInheritorView> list(String keyword, ContentStatus status, HeritageLevel level,
            int page, int size) {
        CurrentUser me = SecurityUtils.current();
        Long creatorId = me.is(Role.EDITOR) ? me.id() : null;
        Sort order = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
        return PageResult.of(
                inheritorRepository.findAll(filter(keyword, status, level, creatorId),
                        QueryHelper.pageable(page, size, order)),
                AdminInheritorView::from);
    }

    @Transactional(readOnly = true)
    public AdminInheritorDetail get(Long id) {
        return AdminInheritorDetail.from(load(id));
    }

    @Transactional
    public AdminInheritorDetail create(InheritorRequest req) {
        CurrentUser me = SecurityUtils.current();
        Inheritor p = new Inheritor();
        p.setCreator(userRepository.getReferenceById(me.id()));
        p.setStatus(ContentStatus.DRAFT);
        apply(p, req);
        inheritorRepository.saveAndFlush(p);
        // 同步媒体关联（封面、富文本引用）
        contentMediaService.syncMedia(ContentType.INHERITOR, p.getId(),
                req.coverId(), null, p.getContent());
        log.info("{} 新建了传承人草稿 #{}：{}", me.username(), p.getId(), p.getName());
        return AdminInheritorDetail.from(p);
    }

    /** 保存修改。被驳回或已下架的内容修改后回到草稿；待审核和已发布的内容不能直接修改。 */
    @Transactional
    public AdminInheritorDetail update(Long id, InheritorRequest req) {
        Inheritor p = load(id);
        if (req.version() == null) {
            throw BusinessException.badRequest("缺少 version 字段，请刷新后重试");
        }
        if (req.version().intValue() != p.getVersion()) {
            throw BusinessException.conflict("内容已被他人修改，请刷新后重试");
        }
        switch (p.getStatus()) {
            case PENDING -> throw BusinessException.conflict("待审核的内容不能修改，请等待审核结果");
            case PUBLISHED -> throw BusinessException.conflict("已发布的内容暂不支持直接修改，请先下架");
            case REJECTED, OFFLINE -> transit(p, ContentStatus.DRAFT);
            case DRAFT -> {
            }
        }
        apply(p, req);
        inheritorRepository.saveAndFlush(p);
        // 同步媒体关联（封面、富文本引用）
        contentMediaService.syncMedia(ContentType.INHERITOR, p.getId(),
                req.coverId(), null, p.getContent());
        log.info("{} 修改了传承人 #{}：{}", SecurityUtils.current().username(), id, p.getName());
        return AdminInheritorDetail.from(p);
    }

    /** 提交审核：草稿 → 待审核，同时校验必填项。 */
    @Transactional
    public AdminInheritorDetail submit(Long id) {
        Inheritor p = load(id);
        if (p.getStatus() != ContentStatus.DRAFT) {
            throw BusinessException.conflict("只有草稿可以提交审核，当前状态为「" + p.getStatus().getLabel() + "」");
        }
        checkComplete(p);
        transit(p, ContentStatus.PENDING);
        inheritorRepository.saveAndFlush(p);
        auditLogService.record(ContentType.INHERITOR, p, AuditAction.SUBMIT, ContentStatus.DRAFT, null);
        log.info("{} 提交了传承人 #{} 的审核", SecurityUtils.current().username(), id);
        return AdminInheritorDetail.from(p);
    }

    /** 下架：已发布 → 已下架。 */
    @Transactional
    public AdminInheritorDetail offline(Long id, String reason) {
        Inheritor p = load(id);
        ContentStatus from = p.getStatus();
        transit(p, ContentStatus.OFFLINE);
        inheritorRepository.saveAndFlush(p);
        auditLogService.record(ContentType.INHERITOR, p, AuditAction.OFFLINE, from, reason);
        log.info("{} 下架了传承人 #{}，原因：{}", SecurityUtils.current().username(), id,
                reason == null || reason.isBlank() ? "（未填写）" : reason.strip());
        return AdminInheritorDetail.from(p);
    }

    /** 只能删除从未发布过的草稿或被驳回的内容；关联表里的记录随传承人一起删除。 */
    @Transactional
    public void delete(Long id) {
        Inheritor p = load(id);
        ContentStatus s = p.getStatus();
        boolean deletable = (s == ContentStatus.DRAFT || s == ContentStatus.REJECTED) && p.getPublishedAt() == null;
        if (!deletable) {
            throw BusinessException.conflict("只能删除从未发布过的草稿或已驳回内容");
        }
        // 先清理媒体关联和引用计数
        contentMediaService.deleteAllByContent(ContentType.INHERITOR, id);
        inheritorRepository.delete(p);
        log.info("{} 删除了传承人 #{}：{}", SecurityUtils.current().username(), id, p.getName());
    }

    /** 传承人的审核记录（含驳回原因），编辑只能查看自己的。 */
    @Transactional(readOnly = true)
    public List<AuditLogView> auditLogs(Long id) {
        load(id);
        return auditLogService.history(ContentType.INHERITOR, id);
    }

    /** 加载并校验可见性：编辑访问别人的传承人时按不存在处理，不暴露其存在。 */
    private Inheritor load(Long id) {
        Inheritor p = inheritorRepository.findWithDetailsById(id)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
        CurrentUser me = SecurityUtils.current();
        if (me.is(Role.EDITOR) && !p.getCreator().getId().equals(me.id())) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        return p;
    }

    private static void transit(Inheritor p, ContentStatus target) {
        p.getStatus().checkTransitTo(target);
        p.setStatus(target);
    }

    private void apply(Inheritor p, InheritorRequest req) {
        p.setName(req.name().strip());
        p.setLevel(req.level());
        p.setRegion(trimToNull(req.region()));
        p.setBirthYear(req.birthYear());
        p.setSummary(trimToNull(req.summary()));
        p.setContent(HtmlSanitizer.clean(req.content()));
        syncItems(p, req.itemIds());
    }

    /** 按请求覆盖关联展品：去掉不在列表里的，新加入的必须已发布；原有的即使已下架也可以保留。 */
    private void syncItems(Inheritor p, List<Long> itemIds) {
        Set<Long> wanted = itemIds == null ? Set.of() : new LinkedHashSet<>(itemIds);
        Set<HeritageItem> items = p.getItems();
        items.removeIf(i -> !wanted.contains(i.getId()));
        Set<Long> linked = new HashSet<>();
        for (HeritageItem i : items) {
            linked.add(i.getId());
        }
        List<Long> added = wanted.stream().filter(itemId -> !linked.contains(itemId)).toList();
        items.addAll(itemLoader.load(added).values());
    }

    private static void checkComplete(Inheritor p) {
        List<String> missing = new ArrayList<>();
        if (p.getLevel() == null) {
            missing.add("级别");
        }
        if (p.getRegion() == null) {
            missing.add("地区");
        }
        if (p.getSummary() == null) {
            missing.add("简介");
        }
        if (!HtmlSanitizer.hasContent(p.getContent())) {
            missing.add("生平");
        }
        if (!missing.isEmpty()) {
            throw BusinessException.badRequest("提交审核前请补全：" + String.join("、", missing));
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    private static Specification<Inheritor> filter(String keyword, ContentStatus status, HeritageLevel level,
            Long creatorId) {
        String pattern = QueryHelper.containsPattern(keyword);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (pattern != null) {
                predicates.add(cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (level != null) {
                predicates.add(cb.equal(root.get("level"), level));
            }
            if (creatorId != null) {
                predicates.add(cb.equal(root.get("creator").get("id"), creatorId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
