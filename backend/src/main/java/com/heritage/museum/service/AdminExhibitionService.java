package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
import com.heritage.museum.dto.AdminExhibitionDetail;
import com.heritage.museum.dto.AdminExhibitionView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.ExhibitionItemRequest;
import com.heritage.museum.dto.ExhibitionRequest;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.Exhibition;
import com.heritage.museum.entity.ExhibitionItem;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.Role;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ExhibitionRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.Predicate;

/**
 * 后台专题展览管理，权限和流程与展品一致（见 AdminItemService）：
 * 编辑只能看到和修改自己创建的展览（别人的返回 404），审核员和管理员可以看到全部并执行下架。
 * 展品编排按请求覆盖保存：已在展览里的展品复用原来的行，只改顺序和解说，
 * 避免先删后插撞上 (exhibition_id, item_id) 唯一约束。
 */
@Service
public class AdminExhibitionService {

    private static final Logger log = LoggerFactory.getLogger(AdminExhibitionService.class);
    private static final String NOT_FOUND = "展览不存在";

    private final ExhibitionRepository exhibitionRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final PublishedItemLoader itemLoader;
    private final ContentMediaService contentMediaService;

    @PersistenceContext
    private EntityManager entityManager;

    public AdminExhibitionService(ExhibitionRepository exhibitionRepository, UserRepository userRepository,
            AuditLogService auditLogService, PublishedItemLoader itemLoader,
            ContentMediaService contentMediaService) {
        this.exhibitionRepository = exhibitionRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.itemLoader = itemLoader;
        this.contentMediaService = contentMediaService;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminExhibitionView> list(String keyword, ContentStatus status, int page, int size) {
        CurrentUser me = SecurityUtils.current();
        Long creatorId = me.is(Role.EDITOR) ? me.id() : null;
        Sort order = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
        return PageResult.of(
                exhibitionRepository.findAll(filter(keyword, status, creatorId),
                        QueryHelper.pageable(page, size, order)),
                AdminExhibitionView::from);
    }

    @Transactional(readOnly = true)
    public AdminExhibitionDetail get(Long id) {
        return AdminExhibitionDetail.from(load(id));
    }

    @Transactional
    public AdminExhibitionDetail create(ExhibitionRequest req) {
        CurrentUser me = SecurityUtils.current();
        Exhibition e = new Exhibition();
        e.setCreator(userRepository.getReferenceById(me.id()));
        e.setStatus(ContentStatus.DRAFT);
        apply(e, req);
        exhibitionRepository.saveAndFlush(e);
        // 同步媒体关联（封面、富文本引用）
        contentMediaService.syncMedia(ContentType.EXHIBITION, e.getId(),
                req.coverId(), null, e.getContent());
        log.info("{} 新建了展览草稿 #{}：{}", me.username(), e.getId(), e.getName());
        return AdminExhibitionDetail.from(e);
    }

    /** 保存修改。被驳回或已下架的内容修改后回到草稿；待审核和已发布的内容不能直接修改。 */
    @Transactional
    public AdminExhibitionDetail update(Long id, ExhibitionRequest req) {
        Exhibition e = load(id);
        if (req.version() == null) {
            throw BusinessException.badRequest("缺少 version 字段，请刷新后重试");
        }
        if (req.version().intValue() != e.getVersion()) {
            throw BusinessException.conflict("内容已被他人修改，请刷新后重试");
        }
        switch (e.getStatus()) {
            case PENDING -> throw BusinessException.conflict("待审核的内容不能修改，请等待审核结果");
            case PUBLISHED -> throw BusinessException.conflict("已发布的内容暂不支持直接修改，请先下架");
            case REJECTED, OFFLINE -> transit(e, ContentStatus.DRAFT);
            case DRAFT -> {
            }
        }
        boolean itemsChanged = apply(e, req);
        if (itemsChanged) {
            // 展品编排存在 exhibition_item 表里，只改展品或顺序时 exhibition 行本身没有变化，version 不会自增。
            // 这里立即强制自增一次，让并发编辑和审核时的版本检查能发现展品编排的变动。
            entityManager.lock(e, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        }
        exhibitionRepository.saveAndFlush(e);
        // 同步媒体关联（封面、富文本引用）
        contentMediaService.syncMedia(ContentType.EXHIBITION, e.getId(),
                req.coverId(), null, e.getContent());
        log.info("{} 修改了展览 #{}：{}", SecurityUtils.current().username(), id, e.getName());
        return AdminExhibitionDetail.from(e);
    }

    /** 提交审核：草稿 → 待审核，同时校验必填项和展品状态。 */
    @Transactional
    public AdminExhibitionDetail submit(Long id) {
        Exhibition e = load(id);
        if (e.getStatus() != ContentStatus.DRAFT) {
            throw BusinessException.conflict("只有草稿可以提交审核，当前状态为「" + e.getStatus().getLabel() + "」");
        }
        checkComplete(e);
        transit(e, ContentStatus.PENDING);
        exhibitionRepository.saveAndFlush(e);
        auditLogService.record(ContentType.EXHIBITION, e, AuditAction.SUBMIT, ContentStatus.DRAFT, null);
        log.info("{} 提交了展览 #{} 的审核", SecurityUtils.current().username(), id);
        return AdminExhibitionDetail.from(e);
    }

    /** 下架：已发布 → 已下架。 */
    @Transactional
    public AdminExhibitionDetail offline(Long id, String reason) {
        Exhibition e = load(id);
        ContentStatus from = e.getStatus();
        transit(e, ContentStatus.OFFLINE);
        exhibitionRepository.saveAndFlush(e);
        auditLogService.record(ContentType.EXHIBITION, e, AuditAction.OFFLINE, from, reason);
        log.info("{} 下架了展览 #{}，原因：{}", SecurityUtils.current().username(), id,
                reason == null || reason.isBlank() ? "（未填写）" : reason.strip());
        return AdminExhibitionDetail.from(e);
    }

    /** 只能删除从未发布过的草稿或被驳回的内容；展品编排随展览一起删除。 */
    @Transactional
    public void delete(Long id) {
        Exhibition e = load(id);
        ContentStatus s = e.getStatus();
        boolean deletable = (s == ContentStatus.DRAFT || s == ContentStatus.REJECTED) && e.getPublishedAt() == null;
        if (!deletable) {
            throw BusinessException.conflict("只能删除从未发布过的草稿或已驳回内容");
        }
        // 先清理媒体关联和引用计数
        contentMediaService.deleteAllByContent(ContentType.EXHIBITION, id);
        exhibitionRepository.delete(e);
        log.info("{} 删除了展览 #{}：{}", SecurityUtils.current().username(), id, e.getName());
    }

    /** 展览的审核记录（含驳回原因），编辑只能查看自己的。 */
    @Transactional(readOnly = true)
    public List<AuditLogView> auditLogs(Long id) {
        load(id);
        return auditLogService.history(ContentType.EXHIBITION, id);
    }

    /** 加载并校验可见性：编辑访问别人的展览时按不存在处理，不暴露其存在。 */
    private Exhibition load(Long id) {
        Exhibition e = exhibitionRepository.findWithDetailsById(id)
                .orElseThrow(() -> BusinessException.notFound(NOT_FOUND));
        CurrentUser me = SecurityUtils.current();
        if (me.is(Role.EDITOR) && !e.getCreator().getId().equals(me.id())) {
            throw BusinessException.notFound(NOT_FOUND);
        }
        return e;
    }

    private static void transit(Exhibition e, ContentStatus target) {
        e.getStatus().checkTransitTo(target);
        e.setStatus(target);
    }

    /** 写入请求内容，返回展品编排是否有变化。 */
    private boolean apply(Exhibition e, ExhibitionRequest req) {
        if (req.startDate() != null && req.endDate() != null && req.endDate().isBefore(req.startDate())) {
            throw BusinessException.badRequest("结束日期不能早于开始日期");
        }
        e.setName(req.name().strip());
        e.setSubtitle(trimToNull(req.subtitle()));
        e.setSummary(trimToNull(req.summary()));
        e.setContent(HtmlSanitizer.clean(req.content()));
        e.setStartDate(req.startDate());
        e.setEndDate(req.endDate());
        return syncItems(e, req.items());
    }

    /**
     * 按请求覆盖展品编排。已在展览里的展品复用原来的行（即使已下架也可以保留），新加入的必须已发布；
     * 不在请求里的由 orphanRemoval 删除。
     */
    private boolean syncItems(Exhibition e, List<ExhibitionItemRequest> requested) {
        List<ExhibitionItemRequest> reqs = requested == null ? List.of() : requested;
        Set<Long> ids = new LinkedHashSet<>();
        for (ExhibitionItemRequest r : reqs) {
            if (!ids.add(r.itemId())) {
                throw BusinessException.badRequest("展品 #" + r.itemId() + " 在展览中重复出现");
            }
        }
        Map<Long, ExhibitionItem> existing = new HashMap<>();
        for (ExhibitionItem ei : e.getItems()) {
            existing.put(ei.getItem().getId(), ei);
        }
        List<Long> added = ids.stream().filter(itemId -> !existing.containsKey(itemId)).toList();
        Map<Long, HeritageItem> newItems = itemLoader.load(added);

        boolean changed = !added.isEmpty() || existing.size() != ids.size() - added.size();
        List<ExhibitionItem> result = new ArrayList<>(reqs.size());
        int order = 0;
        for (ExhibitionItemRequest r : reqs) {
            ExhibitionItem ei = existing.get(r.itemId());
            if (ei == null) {
                ei = new ExhibitionItem(e, newItems.get(r.itemId()));
            }
            String note = trimToNull(r.note());
            if (ei.getSortOrder() != order || !Objects.equals(ei.getNote(), note)) {
                changed = true;
            }
            ei.setSortOrder(order++);
            ei.setNote(note);
            result.add(ei);
        }
        e.getItems().clear();
        e.getItems().addAll(result);
        return changed;
    }

    private static void checkComplete(Exhibition e) {
        List<String> missing = new ArrayList<>();
        if (e.getSummary() == null) {
            missing.add("简介");
        }
        if (!HtmlSanitizer.hasContent(e.getContent())) {
            missing.add("正文");
        }
        if (e.getItems().isEmpty()) {
            missing.add("展品");
        }
        if (!missing.isEmpty()) {
            throw BusinessException.badRequest("提交审核前请补全：" + String.join("、", missing));
        }
        List<String> unpublished = e.getItems().stream()
                .map(ExhibitionItem::getItem)
                .filter(i -> i.getStatus() != ContentStatus.PUBLISHED)
                .map(HeritageItem::getName)
                .toList();
        if (!unpublished.isEmpty()) {
            throw BusinessException.badRequest("以下展品已不在发布状态，请移除后再提交：" + String.join("、", unpublished));
        }
    }

    private static String trimToNull(String s) {
        if (s == null) {
            return null;
        }
        String t = s.strip();
        return t.isEmpty() ? null : t;
    }

    private static Specification<Exhibition> filter(String keyword, ContentStatus status, Long creatorId) {
        String pattern = QueryHelper.containsPattern(keyword);
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (pattern != null) {
                predicates.add(cb.like(cb.lower(root.<String>get("name")), pattern, QueryHelper.LIKE_ESCAPE));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (creatorId != null) {
                predicates.add(cb.equal(root.get("creator").get("id"), creatorId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
