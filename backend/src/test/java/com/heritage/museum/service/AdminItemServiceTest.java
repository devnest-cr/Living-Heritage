package com.heritage.museum.service;

import static com.heritage.museum.TestSupport.expectBusinessError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import com.heritage.museum.TestSupport;
import com.heritage.museum.dto.ItemRequest;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.Role;
import com.heritage.museum.entity.User;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.CategoryRepository;
import com.heritage.museum.repository.HeritageItemRepository;
import com.heritage.museum.repository.UserRepository;

/** 展品编辑：版本号冲突、按状态限制修改、编辑只能操作自己的内容。仓库用 Mockito 模拟，不连数据库。 */
class AdminItemServiceTest {

    private static final long ME = 10L;

    private HeritageItemRepository itemRepository;
    private AuditLogService auditLogService;
    private AdminItemService service;
    private User me;

    @BeforeEach
    void setUp() {
        itemRepository = mock(HeritageItemRepository.class);
        auditLogService = mock(AuditLogService.class);
        service = new AdminItemService(itemRepository, mock(CategoryRepository.class), mock(UserRepository.class),
                auditLogService);
        me = TestSupport.user(ME, "editor1");
        TestSupport.login(ME, "editor1", Role.EDITOR);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updateWithStaleVersionIsConflict() {
        stored(ContentStatus.DRAFT, me, 3);
        ItemRequest req = request(2);
        BusinessException e = expectBusinessError(() -> service.update(1L, req), 409);
        assertThat(e.getMessage()).contains("已被他人修改");
        verify(itemRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateWithoutVersionIsBadRequest() {
        stored(ContentStatus.DRAFT, me, 3);
        ItemRequest req = request(null);
        expectBusinessError(() -> service.update(1L, req), 400);
        verify(itemRepository, never()).saveAndFlush(any());
    }

    @Test
    void pendingItemCannotBeEdited() {
        stored(ContentStatus.PENDING, me, 3);
        ItemRequest req = request(3);
        expectBusinessError(() -> service.update(1L, req), 409);
        verify(itemRepository, never()).saveAndFlush(any());
    }

    @Test
    void publishedItemCannotBeEditedDirectly() {
        stored(ContentStatus.PUBLISHED, me, 3);
        ItemRequest req = request(3);
        expectBusinessError(() -> service.update(1L, req), 409);
        verify(itemRepository, never()).saveAndFlush(any());
    }

    @Test
    void editingRejectedItemMovesItBackToDraft() {
        HeritageItem item = stored(ContentStatus.REJECTED, me, 3);
        service.update(1L, request(3));
        assertThat(item.getStatus()).isEqualTo(ContentStatus.DRAFT);
        assertThat(item.getName()).isEqualTo("苏绣（修订）");
        verify(itemRepository).saveAndFlush(item);
    }

    @Test
    void editorCannotTouchOtherEditorsItem() {
        User other = TestSupport.user(99L, "editor2");
        stored(ContentStatus.DRAFT, other, 0);
        ItemRequest req = request(0);
        expectBusinessError(() -> service.update(1L, req), 404);
        verify(itemRepository, never()).saveAndFlush(any());
    }

    @Test
    void onlyDraftCanBeSubmitted() {
        stored(ContentStatus.REJECTED, me, 1);
        expectBusinessError(() -> service.submit(1L), 409);
        verify(itemRepository, never()).saveAndFlush(any());
    }

    @Test
    void incompleteDraftCannotBeSubmitted() {
        HeritageItem item = stored(ContentStatus.DRAFT, me, 1);
        item.setContent("<p>正文</p>");
        BusinessException e = expectBusinessError(() -> service.submit(1L), 400);
        assertThat(e.getMessage()).contains("分类", "级别", "地区", "简介");
        assertThat(item.getStatus()).isEqualTo(ContentStatus.DRAFT);
        verify(itemRepository, never()).saveAndFlush(any());
    }

    private HeritageItem stored(ContentStatus status, User creator, int version) {
        HeritageItem item = TestSupport.item(1L, status, creator, version);
        when(itemRepository.findWithDetailsById(1L)).thenReturn(Optional.of(item));
        return item;
    }

    private static ItemRequest request(Integer version) {
        return new ItemRequest("苏绣（修订）", null, null, null, null, "<p>正文</p>", version);
    }
}
