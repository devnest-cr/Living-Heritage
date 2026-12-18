package com.heritage.museum.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.heritage.museum.exception.BusinessException;

/** 内容状态机：逐一检查 5×5 种流转组合，合法的放行，非法的抛 409。 */
class ContentStatusTest {

    private static final Map<ContentStatus, Set<ContentStatus>> ALLOWED = Map.of(
            ContentStatus.DRAFT, EnumSet.of(ContentStatus.PENDING),
            ContentStatus.PENDING, EnumSet.of(ContentStatus.PUBLISHED, ContentStatus.REJECTED),
            ContentStatus.REJECTED, EnumSet.of(ContentStatus.DRAFT),
            ContentStatus.PUBLISHED, EnumSet.of(ContentStatus.OFFLINE, ContentStatus.PENDING),
            ContentStatus.OFFLINE, EnumSet.of(ContentStatus.DRAFT));

    @ParameterizedTest
    @EnumSource(ContentStatus.class)
    void transitionsFollowRules(ContentStatus from) {
        for (ContentStatus to : ContentStatus.values()) {
            boolean allowed = ALLOWED.get(from).contains(to);
            assertThat(from.canTransitTo(to)).as("%s -> %s", from, to).isEqualTo(allowed);
            if (allowed) {
                assertThatCode(() -> from.checkTransitTo(to)).doesNotThrowAnyException();
            } else {
                assertThatThrownBy(() -> from.checkTransitTo(to))
                        .as("%s -> %s", from, to)
                        .isInstanceOfSatisfying(BusinessException.class, e -> assertThat(e.getCode()).isEqualTo(409));
            }
        }
    }

    @Test
    void noStatusTransitsToItself() {
        for (ContentStatus s : ContentStatus.values()) {
            assertThat(s.canTransitTo(s)).as(s.name()).isFalse();
        }
    }

    @Test
    void draftCannotSkipAudit() {
        assertThat(ContentStatus.DRAFT.canTransitTo(ContentStatus.PUBLISHED)).isFalse();
        assertThat(ContentStatus.REJECTED.canTransitTo(ContentStatus.PUBLISHED)).isFalse();
        assertThat(ContentStatus.OFFLINE.canTransitTo(ContentStatus.PUBLISHED)).isFalse();
    }

    @Test
    void fullLifecycleIsReachable() {
        ContentStatus[] path = {
                ContentStatus.DRAFT, ContentStatus.PENDING, ContentStatus.REJECTED, ContentStatus.DRAFT,
                ContentStatus.PENDING, ContentStatus.PUBLISHED, ContentStatus.OFFLINE, ContentStatus.DRAFT };
        for (int i = 0; i + 1 < path.length; i++) {
            ContentStatus from = path[i];
            ContentStatus to = path[i + 1];
            assertThatCode(() -> from.checkTransitTo(to)).as("%s -> %s", from, to).doesNotThrowAnyException();
        }
    }
}
