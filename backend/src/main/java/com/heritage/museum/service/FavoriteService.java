package com.heritage.museum.service;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.heritage.museum.common.PageResult;
import com.heritage.museum.common.QueryHelper;
import com.heritage.museum.dto.FavoriteRequest;
import com.heritage.museum.dto.FavoriteStatusView;
import com.heritage.museum.dto.FavoriteView;
import com.heritage.museum.entity.AuditableContent;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.Favorite;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.FavoriteRepository;
import com.heritage.museum.repository.UserRepository;
import com.heritage.museum.security.CurrentUser;
import com.heritage.museum.security.SecurityUtils;

/** 收藏：只能收藏已发布的内容，重复收藏直接返回当前状态。 */
@Service
public class FavoriteService {

    private static final Logger log = LoggerFactory.getLogger(FavoriteService.class);

    private final FavoriteRepository favoriteRepository;
    private final UserRepository userRepository;
    private final ContentLookup contentLookup;

    public FavoriteService(FavoriteRepository favoriteRepository, UserRepository userRepository,
            ContentLookup contentLookup) {
        this.favoriteRepository = favoriteRepository;
        this.userRepository = userRepository;
        this.contentLookup = contentLookup;
    }

    @Transactional
    public FavoriteStatusView add(FavoriteRequest req) {
        CurrentUser me = SecurityUtils.current();
        contentLookup.requirePublished(req.type(), req.targetId());
        if (!favoriteRepository.existsByUserIdAndContentTypeAndTargetId(me.id(), req.type(), req.targetId())) {
            Favorite f = new Favorite();
            f.setUser(userRepository.getReferenceById(me.id()));
            f.setContentType(req.type());
            f.setTargetId(req.targetId());
            try {
                favoriteRepository.saveAndFlush(f);
            } catch (DataIntegrityViolationException ex) {
                // 并发重复提交撞上唯一约束；事务已被标记回滚，只能报错，前端刷新状态即可
                throw BusinessException.conflict("已经收藏过了");
            }
            log.debug("{} 收藏了{} #{}", me.username(), req.type().getLabel(), req.targetId());
        }
        return new FavoriteStatusView(true, favoriteRepository.countByContentTypeAndTargetId(req.type(), req.targetId()));
    }

    /** 取消收藏，本来就没收藏也视为成功；不要求内容仍在发布状态（下架内容也能取消）。 */
    @Transactional
    public FavoriteStatusView remove(ContentType type, Long targetId) {
        CurrentUser me = SecurityUtils.current();
        favoriteRepository.deleteOne(me.id(), type, targetId);
        return new FavoriteStatusView(false, favoriteRepository.countByContentTypeAndTargetId(type, targetId));
    }

    @Transactional(readOnly = true)
    public FavoriteStatusView status(ContentType type, Long targetId) {
        CurrentUser me = SecurityUtils.current();
        return new FavoriteStatusView(
                favoriteRepository.existsByUserIdAndContentTypeAndTargetId(me.id(), type, targetId),
                favoriteRepository.countByContentTypeAndTargetId(type, targetId));
    }

    /** 我的收藏，最新的在前；type 为空时返回全部类型。 */
    @Transactional(readOnly = true)
    public PageResult<FavoriteView> mine(ContentType type, int page, int size) {
        CurrentUser me = SecurityUtils.current();
        Pageable pageable = QueryHelper.pageable(page, size,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Favorite> result = type == null
                ? favoriteRepository.findByUserId(me.id(), pageable)
                : favoriteRepository.findByUserIdAndContentType(me.id(), type, pageable);
        Map<ContentType, Map<Long, AuditableContent>> targets =
                contentLookup.resolve(result.getContent(), Favorite::getContentType, Favorite::getTargetId);
        return PageResult.of(result,
                f -> FavoriteView.from(f, ContentLookup.find(targets, f.getContentType(), f.getTargetId())));
    }
}
