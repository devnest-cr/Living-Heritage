package com.heritage.museum.service;

import static com.heritage.museum.TestSupport.expectBusinessError;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.context.SecurityContextHolder;

import com.heritage.museum.TestSupport;
import com.heritage.museum.dto.AuditDecisionRequest;
import com.heritage.museum.entity.AuditAction;
import com.heritage.museum.entity.ContentSnapshot;
import com.heritage.museum.entity.ContentStatus;
import com.heritage.museum.entity.ContentType;
import com.heritage.museum.entity.HeritageItem;
import com.heritage.museum.entity.Role;
import com.heritage.museum.entity.User;
import com.heritage.museum.exception.BusinessException;
import com.heritage.museum.repository.ContentSnapshotRepository;
import com.heritage.museum.repository.UserRepository;

/** 审核台：版本号必须是审核员看到的那一版；通过生成快照，驳回必须填原因。 */
class AuditServiceTest {

    private AuditContentHandler handler;
    private ContentSnapshotRepository snapshotRepository;
    private AuditLogService auditLogService;
    private UserRepository userRepository;
    private AuditService service;
    private HeritageItem item;

    @BeforeEach
    void setUp() {
        handler = mock(AuditContentHandler.class);
        when(handler.type()).thenReturn(ContentType.ITEM);
        snapshotRepository = mock(ContentSnapshotRepository.class);
        auditLogService = mock(AuditLogService.class);
        userRepository = mock(UserRepository.class);
        service = new AuditService(List.of(handler), snapshotRepository, auditLogService, userRepository);

        User creator = TestSupport.user(10L, "editor1");
        item = TestSupport.item(1L, ContentStatus.PENDING, creator, 5);
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("名称", "苏绣");
        when(handler.load(1L)).thenReturn(item);
        when(handler.snapshotFields(item)).thenReturn(fields);
        when(snapshotRepository.saveAndFlush(any(ContentSnapshot.class))).thenAnswer(inv -> inv.getArgument(0));
        TestSupport.login(20L, "auditor1", Role.AUDITOR);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void approveWithStaleVersionIsConflict() {
        AuditDecisionRequest req = decision(4, null);
        BusinessException e = expectBusinessError(() -> service.approve(ContentType.ITEM, 1L, req), 409);
        assertThat(e.getMessage()).contains("刷新");
        assertThat(item.getStatus()).isEqualTo(ContentStatus.PENDING);
        verify(handler, never()).save(any());
        verify(snapshotRepository, never()).saveAndFlush(any());
    }

    @Test
    void approveWithoutVersionIsBadRequest() {
        AuditDecisionRequest req = decision(null, null);
        expectBusinessError(() -> service.approve(ContentType.ITEM, 1L, req), 400);
        verify(handler, never()).save(any());
    }

    @Test
    void approveRequiresPendingStatus() {
        item.setStatus(ContentStatus.DRAFT);
        AuditDecisionRequest req = decision(5, null);
        expectBusinessError(() -> service.approve(ContentType.ITEM, 1L, req), 409);
        verify(handler, never()).save(any());
    }

    @Test
    void approvePublishesAndCreatesSnapshot() {
        service.approve(ContentType.ITEM, 1L, decision(5, null));

        assertThat(item.getStatus()).isEqualTo(ContentStatus.PUBLISHED);
        assertThat(item.getPublishedAt()).isNotNull();
        verify(handler).save(item);

        ArgumentCaptor<ContentSnapshot> captor = ArgumentCaptor.forClass(ContentSnapshot.class);
        verify(snapshotRepository).saveAndFlush(captor.capture());
        ContentSnapshot s = captor.getValue();
        assertThat(s.getContentType()).isEqualTo(ContentType.ITEM);
        assertThat(s.getContentId()).isEqualTo(1L);
        assertThat(s.getSnapshotNo()).isEqualTo(1);
        assertThat(s.getData()).contains("苏绣");
        verify(auditLogService).record(ContentType.ITEM, item, AuditAction.APPROVE, ContentStatus.PENDING, null);
    }

    @Test
    void republishKeepsFirstPublishedAt() {
        LocalDateTime first = LocalDateTime.of(2026, 1, 1, 10, 0);
        item.setPublishedAt(first);
        service.approve(ContentType.ITEM, 1L, decision(5, null));
        assertThat(item.getPublishedAt()).isEqualTo(first);
    }

    @Test
    void rejectRequiresReason() {
        AuditDecisionRequest req = decision(5, "   ");
        expectBusinessError(() -> service.reject(ContentType.ITEM, 1L, req), 400);
        verify(handler, never()).load(any());
        assertThat(item.getStatus()).isEqualTo(ContentStatus.PENDING);
    }

    @Test
    void rejectMovesToRejectedWithoutSnapshot() {
        service.reject(ContentType.ITEM, 1L, decision(5, "  图片不清晰 "));

        assertThat(item.getStatus()).isEqualTo(ContentStatus.REJECTED);
        verify(handler).save(item);
        verify(snapshotRepository, never()).saveAndFlush(any());
        verify(auditLogService).record(ContentType.ITEM, item, AuditAction.REJECT, ContentStatus.PENDING, "图片不清晰");
    }

    @Test
    void rejectWithStaleVersionIsConflict() {
        AuditDecisionRequest req = decision(6, "信息有误");
        expectBusinessError(() -> service.reject(ContentType.ITEM, 1L, req), 409);
        assertThat(item.getStatus()).isEqualTo(ContentStatus.PENDING);
        verify(handler, never()).save(any());
    }

    @Test
    void typeWithoutHandlerIsBadRequest() {
        AuditDecisionRequest req = decision(5, null);
        expectBusinessError(() -> service.approve(ContentType.INHERITOR, 1L, req), 400);
    }

    @Test
    void duplicateHandlerFailsAtStartup() {
        AuditContentHandler another = mock(AuditContentHandler.class);
        when(another.type()).thenReturn(ContentType.ITEM);
        assertThatThrownBy(() -> new AuditService(List.of(handler, another), snapshotRepository, auditLogService,
                userRepository)).isInstanceOf(IllegalStateException.class);
    }

    /** 只用到 version() / reason() 两个访问器，不依赖 record 的参数顺序。 */
    private static AuditDecisionRequest decision(Integer version, String reason) {
        AuditDecisionRequest req = mock(AuditDecisionRequest.class);
        when(req.version()).thenReturn(version);
        when(req.reason()).thenReturn(reason);
        return req;
    }
}
