package com.campusoverflow.discovery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.discovery.domain.notification.Notification;
import com.campusoverflow.discovery.domain.notification.NotificationRepository;
import com.campusoverflow.discovery.domain.notification.NotificationType;
import com.campusoverflow.identity.api.CourseSummary;
import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.qa.api.event.AnswerSubmittedEvent;
import com.campusoverflow.qa.api.event.CommentPostedEvent;
import com.campusoverflow.reputation.api.event.BadgeAwardedEvent;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import com.campusoverflow.shared.domain.ForbiddenException;
import com.campusoverflow.shared.domain.NotFoundException;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 应用层用例测试：通知投影（事件 → 通知）与通知中心查询、已读。
 * 领域对象用真实实现，仓储用内存替身，不启动 Spring 容器、不连数据库。
 */
class DiscoveryApplicationTest {

    private static final Instant NOW = Instant.parse("2026-12-08T02:00:00Z");

    private final InMemoryNotifications notifications = new InMemoryNotifications();
    private final InMemoryUsers users = new InMemoryUsers();
    private final NotificationProjector projector = new NotificationProjector(notifications, users);
    private final NotificationService service = new NotificationService(notifications);

    private final Actor ming = new Actor(1, "小明", Role.STUDENT);
    private final Actor hong = new Actor(2, "小红", Role.STUDENT);

    // ---------- 投影：幂等 ----------

    @Test
    @DisplayName("同一事件重复投递，只生成一条通知")
    void duplicateEventProducesSingleNotification() {
        AnswerSubmittedEvent event = new AnswerSubmittedEvent("evt-1", NOW, 501L, 100L,
                hong.userId(), ming.userId(), "红黑树插入后为什么必须旋转？");

        projector.on(event);
        projector.on(event);

        assertThat(notifications.countUnread(ming.userId())).isEqualTo(1);
    }

    // ---------- 投影：不给自己发通知 ----------

    @Test
    @DisplayName("自己回答自己的问题，不给自己发通知")
    void selfAnswerDoesNotNotify() {
        AnswerSubmittedEvent event = new AnswerSubmittedEvent("evt-2", NOW, 502L, 100L,
                ming.userId(), ming.userId(), "红黑树插入后为什么必须旋转？");

        projector.on(event);

        assertThat(notifications.countUnread(ming.userId())).isZero();
    }

    @Test
    @DisplayName("正常回答后，问题作者收到 ANSWER_RECEIVED 通知")
    void answerSubmittedNotifiesQuestionAuthor() {
        projector.on(new AnswerSubmittedEvent("evt-3", NOW, 503L, 100L,
                hong.userId(), ming.userId(), "红黑树插入后为什么必须旋转？"));

        PageResult<NotificationView> page = service.list(ming, new PageRequest(1, 10));

        assertThat(page.items()).hasSize(1);
        NotificationView view = page.items().get(0);
        assertThat(view.type()).isEqualTo(NotificationType.ANSWER_RECEIVED.name());
        assertThat(view.title()).contains("红黑树插入后为什么必须旋转？");
        assertThat(view.link()).isEqualTo("/questions/100");
        assertThat(view.read()).isFalse();
    }

    // ---------- 投影：@ 提及 ----------

    @Test
    @DisplayName("评论 @ 不存在的昵称：不抛异常，也不产生通知")
    void mentionUnknownNicknameIsIgnored() {
        CommentPostedEvent event = new CommentPostedEvent("evt-4", NOW, 301L, 100L,
                ming.userId(), "@查无此人 这里的插入顺序对吗？");

        assertThatCode(() -> projector.on(event)).doesNotThrowAnyException();
        assertThat(notifications.countUnread(ming.userId())).isZero();
        assertThat(notifications.countUnread(hong.userId())).isZero();
    }

    @Test
    @DisplayName("评论 @ 已存在的昵称：被提及者收到 MENTIONED 通知，并带上问题跳转链接")
    void mentionKnownNicknameNotifies() {
        users.register(hong.userId(), "小红");

        projector.on(new CommentPostedEvent("evt-12", NOW, 302L, 100L, ming.userId(), "@小红 这个解释很清楚"));

        PageResult<NotificationView> page = service.list(hong, new PageRequest(1, 10));
        assertThat(page.items()).hasSize(1);
        assertThat(page.items().get(0).type()).isEqualTo(NotificationType.MENTIONED.name());
        assertThat(page.items().get(0).link()).isEqualTo("/questions/100");
    }

    @Test
    @DisplayName("同一昵称被 @ 两次，只发一条通知")
    void duplicateMentionInSameCommentNotifiesOnce() {
        users.register(hong.userId(), "小红");

        projector.on(new CommentPostedEvent("evt-13", NOW, 303L, 100L, ming.userId(),
                "@小红 你来看看，@小红 顺便说下为什么"));

        assertThat(notifications.countUnread(hong.userId())).isEqualTo(1);
    }

    @Test
    @DisplayName("自己 @ 自己不发通知")
    void selfMentionDoesNotNotify() {
        users.register(ming.userId(), "小明");

        projector.on(new CommentPostedEvent("evt-14", NOW, 304L, 100L, ming.userId(), "@小明 记录一下"));

        assertThat(notifications.countUnread(ming.userId())).isZero();
    }

    // ---------- 已读：越权 ----------

    @Test
    @DisplayName("不能标记别人的通知为已读")
    void cannotMarkOthersNotificationRead() {
        Notification notification = notifications.save(Notification.create(hong.userId(),
                NotificationType.ANSWER_RECEIVED, "你的问题收到了新回答", "", "evt-5", NOW));

        assertThatThrownBy(() -> service.markRead(ming, notification.id()))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("仅通知接收人可以标记已读");
        assertThat(notifications.findById(notification.id()).orElseThrow().read()).isFalse();
    }

    @Test
    @DisplayName("标记不存在的通知：抛 NotFoundException")
    void markMissingNotificationThrowsNotFound() {
        assertThatThrownBy(() -> service.markRead(ming, 999L))
                .isInstanceOf(NotFoundException.class);
    }

    // ---------- 通知中心：列表、未读数、批量已读 ----------

    @Test
    @DisplayName("获得徽章后本人收到 BADGE_AWARDED 通知，重复投递只发一条")
    void badgeAwardedNotifiesOwnerOnce() {
        BadgeAwardedEvent event = new BadgeAwardedEvent("evt-badge", NOW, hong.userId(),
                "FIRST_ACCEPTED", "初露锋芒");

        projector.on(event);
        projector.on(event);

        assertThat(notifications.countUnread(hong.userId())).isEqualTo(1);
        NotificationView view = service.list(hong, new PageRequest(1, 10)).items().get(0);
        assertThat(view.type()).isEqualTo(NotificationType.BADGE_AWARDED.name());
        assertThat(view.title()).contains("初露锋芒");
        assertThat(view.link()).isEqualTo("/users/" + hong.userId() + "/reputation");
    }

    @Test
    @DisplayName("通知列表只返回本人的通知，按 id 倒序")
    void listOnlyOwnNotifications() {
        projector.on(new BountyAwardedEvent("evt-6", NOW, 900L, 100L, ming.userId(), hong.userId(), 50));
        projector.on(new AnswerSubmittedEvent("evt-7", NOW, 504L, 101L,
                hong.userId(), ming.userId(), "另一个问题"));

        PageResult<NotificationView> mine = service.list(ming, new PageRequest(1, 10));
        PageResult<NotificationView> hers = service.list(hong, new PageRequest(1, 10));

        assertThat(mine.items()).hasSize(1);
        assertThat(mine.items().get(0).type()).isEqualTo(NotificationType.ANSWER_RECEIVED.name());
        assertThat(hers.items()).hasSize(1);
        assertThat(hers.items().get(0).type()).isEqualTo(NotificationType.BOUNTY_AWARDED.name());
    }

    @Test
    @DisplayName("标记单条已读后未读数减少，全部已读后归零")
    void markReadAndMarkAllRead() {
        Notification first = notifications.save(Notification.create(hong.userId(),
                NotificationType.MENTIONED, "有人@了你", "", "evt-8", NOW));
        notifications.save(Notification.create(hong.userId(),
                NotificationType.MENTIONED, "有人@了你", "", "evt-9", NOW));

        assertThat(service.unreadCount(hong)).isEqualTo(2);

        service.markRead(hong, first.id());
        assertThat(service.unreadCount(hong)).isEqualTo(1);
        assertThat(notifications.findById(first.id()).orElseThrow().read()).isTrue();

        assertThat(service.markAllRead(hong)).isEqualTo(1);
        assertThat(service.unreadCount(hong)).isZero();
    }

    @Test
    @DisplayName("通知分页返回正确的总数与页码")
    void listIsPaged() {
        for (int i = 0; i < 3; i++) {
            notifications.save(Notification.create(ming.userId(), NotificationType.MENTIONED,
                    "有人@了你", "", "evt-page-" + i, NOW));
        }

        PageResult<NotificationView> firstPage = service.list(ming, new PageRequest(1, 2));

        assertThat(firstPage.items()).hasSize(2);
        assertThat(firstPage.total()).isEqualTo(3);
        assertThat(firstPage.page()).isEqualTo(1);
        assertThat(firstPage.totalPages()).isEqualTo(2);
    }

    /** 通知仓储替身：应用层只依赖端口接口，这里换成内存实现。 */
    static class InMemoryNotifications implements NotificationRepository {

        private final Map<Long, Notification> store = new LinkedHashMap<>();
        private final AtomicLong sequence = new AtomicLong();

        @Override
        public boolean exists(String sourceEventId, long recipientId) {
            return store.values().stream()
                    .anyMatch(n -> n.sourceEventId().equals(sourceEventId) && n.recipientId() == recipientId);
        }

        @Override
        public Notification save(Notification notification) {
            if (notification.id() == null) {
                notification.assignId(sequence.incrementAndGet());
            }
            store.put(notification.id(), notification);
            return notification;
        }

        @Override
        public Optional<Notification> findById(long id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public PageResult<Notification> findByRecipient(long recipientId, PageRequest page) {
            List<Notification> all = store.values().stream()
                    .filter(n -> n.recipientId() == recipientId)
                    .sorted(Comparator.comparing(Notification::id).reversed())
                    .toList();
            int from = Math.min(page.offset(), all.size());
            int to = Math.min(from + page.size(), all.size());
            return new PageResult<>(new ArrayList<>(all.subList(from, to)), all.size(), page.page(), page.size());
        }

        @Override
        public long countUnread(long recipientId) {
            return store.values().stream()
                    .filter(n -> n.recipientId() == recipientId && !n.read())
                    .count();
        }

        @Override
        public int markAllRead(long recipientId) {
            int updated = 0;
            for (Notification n : store.values()) {
                if (n.recipientId() == recipientId && !n.read()) {
                    n.markRead(recipientId);
                    updated++;
                }
            }
            return updated;
        }
    }

    /** Identity 发布语言替身：只实现通知投影用到的按昵称查用户。 */
    static class InMemoryUsers implements IdentityApi {

        private final Map<String, UserSummary> byName = new LinkedHashMap<>();

        void register(long userId, String displayName) {
            byName.put(displayName, new UserSummary(userId, displayName, Role.STUDENT, false, "计算机学院"));
        }

        @Override
        public Optional<UserSummary> findUser(long userId) {
            return byName.values().stream().filter(u -> u.id() == userId).findFirst();
        }

        @Override
        public Map<Long, UserSummary> findUsers(Collection<Long> userIds) {
            Map<Long, UserSummary> result = new LinkedHashMap<>();
            for (Long id : userIds) {
                findUser(id).ifPresent(u -> result.put(id, u));
            }
            return result;
        }

        @Override
        public Optional<UserSummary> findByDisplayName(String displayName) {
            return Optional.ofNullable(byName.get(displayName));
        }

        @Override
        public Optional<CourseSummary> findCourse(long courseId) {
            return Optional.empty();
        }

        @Override
        public boolean canManageCourse(long userId, Long courseId) {
            return false;
        }
    }
}