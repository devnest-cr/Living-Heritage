package com.heritage.museum.service;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.HtmlSanitizer;
import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.AdminItemDetail;
import com.heritage.museum.dto.AdminItemView;
import com.heritage.museum.dto.AuditLogView;
import com.heritage.museum.dto.ItemRequest;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.Category;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.Role;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.CategoryRepository;
import com.heritage.museum.repository.HeritageItemRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

import jakarta.persistence.criteria.Predicate;

/**
 * 后台展品管理。
 * 可见范围：编辑只能看到自己创建的展品（别人的返回 404），审核员和管理员可以看到全部。
 * 写操作（新建、修改、提交、删除）只开放给编辑，由 Controller 的 @PreAuthorize 限定；下架由审核员/管理员执行。
 * 状态修改统一走 transit()，按 ContentStatus 的转移规则校验。
 */
@Service
public class AdminItemService {

    private static final Logger log = LoggerFactory.getLogger(AdminItemService.class);

    private final HeritageItemRepository itemRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final AuditLogService auditLogService;
    private final ContentMediaService contentMediaService;

    public AdminItemService(HeritageItemRepository itemRepository, CategoryRepository categoryRepository,
            UserRepository userRepository, AuditLogService auditLogService,
            ContentMediaService contentMediaService) {
        this.itemRepository = itemRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.auditLogService = auditLogService;
        this.contentMediaService = contentMediaService;
    }

    @Transactional(readOnly = true)
    public PageResult<AdminItemView> list(String keyword, ContentStatus status, Long categoryId, int page, int size) {
        CurrentUser me = SecurityUtils.current();
        Long creatorId = me.is(Role.EDITOR) ? me.id() : null;
        Sort order = Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
        return PageResult.of(
                itemRepository.findAll(filter(keyword, status, categoryId, creatorId),
                        QueryHelper.pageable(page, size, order)),
                AdminItemView::from);
    }

    @Transactional(readOnly = true)
    public AdminItemDetail get(Long id) {
        return AdminItemDetail.from(load(id));
    }

    @Transactional
    public AdminItemDetail create(ItemRequest req) {
        CurrentUser me = SecurityUtils.current();
        HeritageItem item = new HeritageItem();
        item.setCreator(userRepository.getReferenceById(me.id()));
        item.setStatus(ContentStatus.DRAFT);
        apply(item, req);
        itemRepository.saveAndFlush(item);
        // 同步媒体关联（封面、图集、富文本引用）
        contentMediaService.syncMedia(ContentType.ITEM, item.getId(),
                req.coverId(), req.galleryIds(), item.getContent());
        log.info("{} 新建了展品草稿 #{}：{}", me.username(), item.getId(), item.getName());
        return AdminItemDetail.from(item);
    }

    /** 保存修改。被驳回或已下架的内容修改后回到草稿；待审核和已发布的内容不能直接修改。 */
    @Transactional
    public AdminItemDetail update(Long id, ItemRequest req) {
        HeritageItem item = load(id);
        if (req.version() == null) {
            throw BusinessException.badRequest("缺少 version 字段，请刷新后重试");
        }
        if (req.version().intValue() != item.getVersion()) {
            throw BusinessException.conflict("内容已被他人修改，请刷新后重试");
        }
        switch (item.getStatus()) {
            case PENDING -> throw BusinessException.conflict("待审核的内容不能修改，请等待审核结果");
            // 编辑已发布内容需要版本快照保证前台不受影响，在审核模块中启用
            case PUBLISHED -> throw BusinessException.conflict("已发布的内容暂不支持直接修改，请先下架");
            case REJECTED, OFFLINE -> transit(item, ContentStatus.DRAFT);
            case DRAFT -> {
            }
        }
        apply(item, req);
        itemRepository.saveAndFlush(item);
        // 同步媒体关联（封面、图集、富文本引用）
        contentMediaService.syncMedia(ContentType.ITEM, item.getId(),
                req.coverId(), req.galleryIds(), item.getContent());
        log.info("{} 修改了展品 #{}：{}", SecurityUtils.current().username(), id, item.getName());
        return AdminItemDetail.from(item);
    }

    /** 提交审核：草稿 → 待审核，同时校验必填项。 */
    @Transactional
    public AdminItemDetail submit(Long id) {
        HeritageItem item = load(id);
        if (item.getStatus() != ContentStatus.DRAFT) {
            throw BusinessException.conflict("只有草稿可以提交审核，当前状态为「" + item.getStatus().getLabel() + "」");
        }
        checkComplete(item);
        transit(item, ContentStatus.PENDING);
        itemRepository.saveAndFlush(item);
        auditLogService.record(ContentType.ITEM, item, AuditAction.SUBMIT, ContentStatus.DRAFT, null);
        log.info("{} 提交了展品 #{} 的审核", SecurityUtils.current().username(), id);
        return AdminItemDetail.from(item);
    }

    /** 下架：已发布 → 已下架。 */
    @Transactional
    public AdminItemDetail offline(Long id, String reason) {
        HeritageItem item = load(id);
        ContentStatus from = item.getStatus();
        transit(item, ContentStatus.OFFLINE);
        itemRepository.saveAndFlush(item);
        auditLogService.record(ContentType.ITEM, item, AuditAction.OFFLINE, from, reason);
        log.info("{} 下架了展品 #{}，原因：{}", SecurityUtils.current().username(), id,
                reason == null || reason.isBlank() ? "（未填写）" : reason.strip());
        return AdminItemDetail.from(item);
    }

    /** 只能删除从未发布过的草稿或被驳回的内容；发布过的内容只能下架，保留关联数据。 */
    @Transactional
    public void delete(Long id) {
        HeritageItem item = load(id);
        ContentStatus s = item.getStatus();
        boolean deletable = (s == ContentStatus.DRAFT || s == ContentStatus.REJECTED) && item.getPublishedAt() == null;
        if (!deletable) {
            throw BusinessException.conflict("只能删除从未发布过的草稿或已驳回内容");
        }
        // 先清理媒体关联和引用计数
        contentMediaService.deleteAllByContent(ContentType.ITEM, id);
        itemRepository.delete(item);
        log.info("{} 删除了展品 #{}：{}", SecurityUtils.current().username(), id, item.getName());
    }

    /** 展品的审核记录（含驳回原因），编辑只能查看自己的展品。 */
    @Transactional(readOnly = true)
    public List<AuditLogView> auditLogs(Long id) {
        load(id);
        return auditLogService.history(ContentType.ITEM, id);
    }

    /** 加载并校验可见性：编辑访问别人的展品时按不存在处理，不暴露其存在。 */
    private HeritageItem load(Long id) {
        HeritageItem item = itemRepository.findWithDetailsById(id)
                .orElseThrow(() -> BusinessException.notFound("展品不存在"));
        CurrentUser me = SecurityUtils.current();
        if (me.is(Role.EDITOR) && !item.getCreator().getId().equals(me.id())) {
            throw BusinessException.notFound("展品不存在");
        }
        return item;
    }

    private static void transit(HeritageItem item, ContentStatus target) {
        item.getStatus().checkTransitTo(target);
        item.setStatus(target);
    }

    private void apply(HeritageItem item, ItemRequest req) {
        item.setName(req.name().strip());
        item.setCategory(resolveCategory(item, req.categoryId()));
        item.setLevel(req.level());
        item.setRegion(trimToNull(req.region()));
        item.setSummary(trimToNull(req.summary()));
        item.setContent(HtmlSanitizer.clean(req.content()));
    }

    /** 保留原分类时不检查启用状态；改选其他分类时必须是启用的。 */
    private Category resolveCategory(HeritageItem item, Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        Category current = item.getCategory();
        if (current != null && categoryId.equals(current.getId())) {
            return current;
        }
        Category c = categoryRepository.findById(categoryId)
                .orElseThrow(() -> BusinessException.notFound("分类不存在"));
        if (!c.isEnabled()) {
            throw BusinessException.badRequest("分类「" + c.getName() + "」已停用，请选择其他分类");
        }
        return c;
    }

    private static void checkComplete(HeritageItem item) {
        List<String> missing = new ArrayList<>();
        Category c = item.getCategory();
        if (c == null) {
            missing.add("分类");
        } else if (!c.isEnabled()) {
            throw BusinessException.badRequest("分类「" + c.getName() + "」已停用，请更换分类后再提交");
        }
        if (item.getLevel() == null) {
            missing.add("级别");
        }
        if (item.getRegion() == null) {
            missing.add("地区");
        }
        if (item.getSummary() == null) {
            missing.add("简介");
        }
        if (!HtmlSanitizer.hasContent(item.getContent())) {
            missing.add("详情");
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

    private static Specification<HeritageItem> filter(String keyword, ContentStatus status, Long categoryId,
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
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (creatorId != null) {
                predicates.add(cb.equal(root.get("creator").get("id"), creatorId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
