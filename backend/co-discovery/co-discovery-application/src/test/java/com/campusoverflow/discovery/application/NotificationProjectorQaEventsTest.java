package com.campusoverflow.discovery.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.discovery.domain.notification.NotificationType;
import com.campusoverflow.qa.api.event.AnswerAcceptedEvent;
import com.campusoverflow.qa.api.event.AnswerEndorsedEvent;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 问答侧两个事件的投影用例：回答被采纳、回答获教师认证。
 *
 * <p>DiscoveryApplicationTest 覆盖了 AnswerSubmitted 与 CommentPosted，这两个事件此前完全没有用例。
 * 它们的共同风险是接收人极易写错——通知应发给<b>回答作者</b>（answerAuthorId），
 * 而不是提问者（questionAuthorId）；且操作人等于作者时不应发通知。
 * 现有测试无法发现这类参数错位，用例里刻意让四个 ID 互不相等来锁住这一点。</p>
 */
class NotificationProjectorQaEventsTest {

    private static final Instant NOW = Instant.parse("2026-12-08T02:00:00Z");
    private static final String QUESTION_TITLE = "红黑树插入后为什么必须旋转？";

    private static final long ANSWER_ID = 501L;
    private static final long QUESTION_ID = 100L;
    private static final long ANSWER_AUTHOR = 1L;
    private static final long QUESTION_OWNER = 2L;
    private static final long ACTOR = 9L;

    private final DiscoveryApplicationTest.InMemoryNotifications notifications =
            new DiscoveryApplicationTest.InMemoryNotifications();
    private final DiscoveryApplicationTest.InMemoryUsers users = new DiscoveryApplicationTest.InMemoryUsers();
    private final NotificationProjector projector = new NotificationProjector(notifications, users);
    private final NotificationService service = new NotificationService(notifications);

    private final Actor author = new Actor(ANSWER_AUTHOR, "回答者", Role.STUDENT);

    // ---------- 回答被采纳 ----------

    @Test
    @DisplayName("回答被他人采纳：通知发给回答作者，而不是提问者")
    void acceptedAnswerNotifiesAnswerAuthorNotQuestionOwner() {
        projector.on(new AnswerAcceptedEvent("evt-acc-1", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, QUESTION_OWNER, ACTOR, QUESTION_TITLE));

        assertThat(notifications.countUnread(ANSWER_AUTHOR)).isEqualTo(1);
        assertThat(notifications.countUnread(QUESTION_OWNER)).isZero();

        NotificationView view = service.list(author, new PageRequest(1, 10)).items().get(0);
        assertThat(view.type()).isEqualTo(NotificationType.ANSWER_ACCEPTED.name());
        assertThat(view.title()).isEqualTo("你的回答被采纳（问题：" + QUESTION_TITLE + "）");
        assertThat(view.link()).isEqualTo("/questions/" + QUESTION_ID);
        assertThat(view.read()).isFalse();
    }

    @Test
    @DisplayName("作者采纳自己的回答：不发通知")
    void selfAcceptedAnswerDoesNotNotify() {
        projector.on(new AnswerAcceptedEvent("evt-acc-2", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, QUESTION_OWNER, ANSWER_AUTHOR, QUESTION_TITLE));

        assertThat(notifications.countUnread(ANSWER_AUTHOR)).isZero();
        assertThat(notifications.countUnread(QUESTION_OWNER)).isZero();
    }

    @Test
    @DisplayName("采纳事件重复投递：只生成一条通知")
    void duplicateAcceptedEventProducesSingleNotification() {
        AnswerAcceptedEvent event = new AnswerAcceptedEvent("evt-acc-3", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, QUESTION_OWNER, ACTOR, QUESTION_TITLE);

        projector.on(event);
        projector.on(event);

        assertThat(notifications.countUnread(ANSWER_AUTHOR)).isEqualTo(1);
    }

    // ---------- 回答获教师认证 ----------

    @Test
    @DisplayName("回答被教师认证：通知发给回答作者，并跳转到问题详情")
    void endorsedAnswerNotifiesAnswerAuthor() {
        projector.on(new AnswerEndorsedEvent("evt-end-1", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, ACTOR, QUESTION_TITLE));

        assertThat(notifications.countUnread(ANSWER_AUTHOR)).isEqualTo(1);
        assertThat(notifications.countUnread(ACTOR)).isZero();

        NotificationView view = service.list(author, new PageRequest(1, 10)).items().get(0);
        assertThat(view.type()).isEqualTo(NotificationType.ANSWER_ENDORSED.name());
        assertThat(view.title()).isEqualTo("你的回答获得教师认证（问题：" + QUESTION_TITLE + "）");
        assertThat(view.link()).isEqualTo("/questions/" + QUESTION_ID);
    }

    @Test
    @DisplayName("操作人认证自己的回答：不发通知")
    void selfEndorsedAnswerDoesNotNotify() {
        projector.on(new AnswerEndorsedEvent("evt-end-2", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, ANSWER_AUTHOR, QUESTION_TITLE));

        assertThat(notifications.countUnread(ANSWER_AUTHOR)).isZero();
    }

    @Test
    @DisplayName("两个事件的 eventId 不同即视为不同通知，各自落一条")
    void differentEventsProduceSeparateNotifications() {
        projector.on(new AnswerEndorsedEvent("evt-end-3", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, ACTOR, QUESTION_TITLE));
        projector.on(new AnswerAcceptedEvent("evt-acc-4", NOW, ANSWER_ID, QUESTION_ID,
                ANSWER_AUTHOR, QUESTION_OWNER, ACTOR, QUESTION_TITLE));

        assertThat(notifications.countUnread(ANSWER_AUTHOR)).isEqualTo(2);
        assertThat(service.list(author, new PageRequest(1, 10)).items())
                .extracting(NotificationView::type)
                .containsExactlyInAnyOrder(NotificationType.ANSWER_ENDORSED.name(),
                        NotificationType.ANSWER_ACCEPTED.name());
    }
}
