package com.campusoverflow.discovery.domain.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.shared.domain.ForbiddenException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Notification 的边界与状态语义：标题截断保护、已读幂等、越权校验顺序、重建与赋号。
 *
 * <p>DiscoveryDomainTest 覆盖了"仅接收人可标已读"的主路径，这里补齐它没有触达的分支：
 * 200 字符截断边界、重复标记已读、已读后越权仍被拒绝、reconstitute 保留持久化状态。</p>
 */
class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-12-08T12:00:00Z");
    private static final long RECIPIENT = 7L;

    private static Notification newNotification(String title) {
        return Notification.create(RECIPIENT, NotificationType.ANSWER_RECEIVED, title, "/questions/1", "evt-1", NOW);
    }

    @Test
    void titleIsTruncatedTo200Characters() {
        String tooLong = "长".repeat(201);

        assertThat(newNotification(tooLong).title())
                .hasSize(200)
                .isEqualTo(tooLong.substring(0, 200));
    }

    @Test
    void titleOfExactly200CharactersIsKeptIntact() {
        String boundary = "长".repeat(200);

        assertThat(newNotification(boundary).title()).isEqualTo(boundary).hasSize(200);
    }

    @Test
    void shortTitleIsNotModified() {
        assertThat(newNotification("你的问题收到新回答").title()).isEqualTo("你的问题收到新回答");
    }

    @Test
    void nullTitleIsAcceptedBecauseOnlyLengthIsGuarded() {
        Notification n = newNotification(null);

        assertThat(n.title()).isNull();
        assertThat(n.read()).isFalse();
        assertThat(n.id()).isNull();
    }

    @Test
    void createRequiresTypeSourceEventIdAndClock() {
        assertThatThrownBy(() -> Notification.create(RECIPIENT, null, "t", "/q/1", "evt-1", NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Notification.create(RECIPIENT, NotificationType.MENTIONED, "t", "/q/1", null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Notification.create(RECIPIENT, NotificationType.MENTIONED, "t", "/q/1", "evt-1", null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void markReadIsIdempotent() {
        Notification n = newNotification("t");

        n.markRead(RECIPIENT);
        assertThat(n.read()).isTrue();

        n.markRead(RECIPIENT);
        assertThat(n.read()).isTrue();
    }

    @Test
    void nonRecipientIsStillRejectedAfterNotificationIsRead() {
        Notification n = newNotification("t");
        n.markRead(RECIPIENT);

        assertThatThrownBy(() -> n.markRead(8L))
                .isInstanceOfSatisfying(ForbiddenException.class, e -> {
                    assertThat(e.code()).isEqualTo("DIS-3001");
                    assertThat(e.suggestedStatus()).isEqualTo(403);
                });
    }

    @Test
    void reconstituteRestoresPersistedState() {
        Notification n = Notification.reconstitute(99L, RECIPIENT, NotificationType.BADGE_AWARDED, "已获得徽章",
                "/profile/badges", "evt-9", true, NOW);

        assertThat(n.id()).isEqualTo(99L);
        assertThat(n.recipientId()).isEqualTo(RECIPIENT);
        assertThat(n.type()).isEqualTo(NotificationType.BADGE_AWARDED);
        assertThat(n.link()).isEqualTo("/profile/badges");
        assertThat(n.sourceEventId()).isEqualTo("evt-9");
        assertThat(n.read()).isTrue();
        assertThat(n.createdAt()).isEqualTo(NOW);
    }

    @Test
    void assignIdFillsIdentifier() {
        Notification n = newNotification("t");
        assertThat(n.id()).isNull();

        n.assignId(42L);
        assertThat(n.id()).isEqualTo(42L);
    }
}
