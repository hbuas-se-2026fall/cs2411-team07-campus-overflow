package com.campusoverflow.reputation.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.shared.domain.BusinessRuleException;
import com.campusoverflow.shared.domain.ConflictException;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * 悬赏与徽章规则的边界值补充测试。
 *
 * <p>现有 BountyAndAccountTest 覆盖了主流程；本类专门补齐积分与期限的临界值、
 * 终态不可再变、到期判定边界和徽章累积阈值，避免边界回归。</p>
 */
class ReputationBoundaryTest {

    private static final Instant NOW = Instant.parse("2026-10-08T02:00:00Z");
    private final Actor teacher = new Actor(9, "王老师", Role.TEACHER);

    @Test
    void bountyPointsBoundariesAreEnforced() {
        assertThatThrownBy(() -> Bounty.open(10, true, teacher, true, Bounty.MIN_POINTS - 1, 7, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("悬赏积分");
        assertThat(Bounty.open(10, true, teacher, true, Bounty.MIN_POINTS, 7, NOW).points())
                .isEqualTo(Bounty.MIN_POINTS);
        assertThat(Bounty.open(10, true, teacher, true, Bounty.MAX_POINTS, 7, NOW).points())
                .isEqualTo(Bounty.MAX_POINTS);
        assertThatThrownBy(() -> Bounty.open(10, true, teacher, true, Bounty.MAX_POINTS + 1, 7, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void bountyDurationBoundariesAreEnforced() {
        assertThatThrownBy(() -> Bounty.open(10, true, teacher, true, 50, Bounty.MIN_DAYS - 1, NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("悬赏期限");
        assertThat(Bounty.open(10, true, teacher, true, 50, Bounty.MIN_DAYS, NOW).expiresAt())
                .isEqualTo(NOW.plus(Duration.ofDays(Bounty.MIN_DAYS)));
        assertThat(Bounty.open(10, true, teacher, true, 50, Bounty.MAX_DAYS, NOW).expiresAt())
                .isEqualTo(NOW.plus(Duration.ofDays(Bounty.MAX_DAYS)));
        assertThatThrownBy(() -> Bounty.open(10, true, teacher, true, 50, Bounty.MAX_DAYS + 1, NOW))
                .isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void closedBountyRejectsFurtherSettlement() {
        Bounty bounty = Bounty.open(10, true, teacher, true, 50, 7, NOW);
        Instant closedAt = NOW.plus(Duration.ofDays(7));
        bounty.close(closedAt);

        assertThat(bounty.status()).isEqualTo(BountyStatus.EXPIRED);
        assertThat(bounty.closedAt()).isEqualTo(closedAt);
        assertThatThrownBy(() -> bounty.award(1, 3, closedAt)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> bounty.close(closedAt)).isInstanceOf(ConflictException.class);
    }

    @Test
    void dueIsInclusiveAtExpiryInstant() {
        Bounty bounty = Bounty.open(10, true, teacher, true, 50, 1, NOW);
        assertThat(bounty.isDue(bounty.expiresAt().minusSeconds(1))).isFalse();
        assertThat(bounty.isDue(bounty.expiresAt())).isTrue();
        assertThat(bounty.isDue(bounty.expiresAt().plusSeconds(1))).isTrue();
    }

    @Test
    void badgeThresholdsAreCumulative() {
        assertThat(BadgePolicy.forAcceptedCount(0)).isEmpty();
        assertThat(BadgePolicy.forAcceptedCount(1)).containsExactly(BadgeType.FIRST_ACCEPTED);
        assertThat(BadgePolicy.forAcceptedCount(9)).containsExactly(BadgeType.FIRST_ACCEPTED);
        assertThat(BadgePolicy.forAcceptedCount(10))
                .containsExactlyInAnyOrder(BadgeType.FIRST_ACCEPTED, BadgeType.HELPER_10);

        assertThat(BadgePolicy.forReputation(99)).isEmpty();
        assertThat(BadgePolicy.forReputation(100)).containsExactly(BadgeType.REPUTATION_100);
        assertThat(BadgePolicy.forReputation(999)).containsExactly(BadgeType.REPUTATION_100);
        assertThat(BadgePolicy.forReputation(1000))
                .containsExactlyInAnyOrder(BadgeType.REPUTATION_100, BadgeType.REPUTATION_1000);
    }

    @Test
    void bountyIdCannotBeAssignedTwice() {
        Bounty bounty = Bounty.open(10, true, teacher, true, 50, 7, NOW);
        bounty.assignId(1L);
        assertThat(bounty.id()).isEqualTo(1L);
        assertThatThrownBy(() -> bounty.assignId(2L)).isInstanceOf(IllegalStateException.class);
    }
}
