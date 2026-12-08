package com.campusoverflow.discovery.application;

import com.campusoverflow.discovery.domain.notification.MentionParser;
import com.campusoverflow.discovery.domain.notification.Notification;
import com.campusoverflow.discovery.domain.notification.NotificationRepository;
import com.campusoverflow.discovery.domain.notification.NotificationType;
import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.qa.api.event.AnswerAcceptedEvent;
import com.campusoverflow.qa.api.event.AnswerEndorsedEvent;
import com.campusoverflow.qa.api.event.AnswerSubmittedEvent;
import com.campusoverflow.qa.api.event.CommentPostedEvent;
import com.campusoverflow.reputation.api.event.BadgeAwardedEvent;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

/**
 * 通知中心：把上游事件转换为站内通知。
 * 所有事件处理都以 (sourceEventId, recipientId) 做幂等，重复投递不会产生重复通知。
 */
@Component
public class NotificationProjector {

    private final NotificationRepository notificationRepository;
    private final IdentityApi identity;

    public NotificationProjector(NotificationRepository notificationRepository, IdentityApi identity) {
        this.notificationRepository = notificationRepository;
        this.identity = identity;
    }

    @EventListener
    @Transactional
    public void on(AnswerSubmittedEvent e) {
        if (e.questionAuthorId() != e.answerAuthorId()) {
            String title = String.format("你的问题「%s」收到了新回答", e.questionTitle());
            notify(e.questionAuthorId(), NotificationType.ANSWER_RECEIVED, title, questionLink(e.questionId()),
                    e.eventId());
        }
    }

    @EventListener
    @Transactional
    public void on(AnswerAcceptedEvent e) {
        if (e.answerAuthorId() != e.acceptedById()) {
            String title = String.format("你的回答被采纳（问题：%s）", e.questionTitle());
            notify(e.answerAuthorId(), NotificationType.ANSWER_ACCEPTED, title, questionLink(e.questionId()),
                    e.eventId());
        }
    }

    @EventListener
    @Transactional
    public void on(AnswerEndorsedEvent e) {
        if (e.answerAuthorId() != e.endorserId()) {
            String title = String.format("你的回答获得教师认证（问题：%s）", e.questionTitle());
            notify(e.answerAuthorId(), NotificationType.ANSWER_ENDORSED, title, questionLink(e.questionId()),
                    e.eventId());
        }
    }

    @EventListener
    @Transactional
    public void on(CommentPostedEvent e) {
        Set<String> mentions = MentionParser.extract(e.body());
        for (String nickname : mentions) {
            identity.findByDisplayName(nickname)
                    // 昵称解析不到用户时直接跳过，不抛异常
                    .map(UserSummary::id)
                    // 自己 @ 自己不发通知
                    .filter(userId -> userId != e.authorId())
                    .ifPresent(userId -> notify(userId, NotificationType.MENTIONED,
                            "有人在评论中提到了你", questionLink(e.questionId()), e.eventId()));
        }
    }

    @EventListener
    @Transactional
    public void on(BountyAwardedEvent e) {
        String title = String.format("你获得悬赏奖励，分值：%d", e.points());
        notify(e.winnerId(), NotificationType.BOUNTY_AWARDED, title, questionLink(e.questionId()), e.eventId());
    }

    /** 徽章由声誉上下文授予，这里只负责通知本人；跳转到个人声誉页。 */
    @EventListener
    @Transactional
    public void on(BadgeAwardedEvent e) {
        String title = String.format("获得新徽章「%s」", e.badgeName());
        notify(e.userId(), NotificationType.BADGE_AWARDED, title, reputationLink(e.userId()), e.eventId());
    }

    /** 通知点击后跳转到对应问题详情页，和前端路由 /questions/:id 保持一致。 */
    private static String questionLink(long questionId) {
        return "/questions/" + questionId;
    }

    private static String reputationLink(long userId) {
        return "/users/" + userId + "/reputation";
    }

    private void notify(long recipientId,
                        NotificationType type,
                        String title,
                        String link,
                        String sourceEventId) {
        // 幂等：同一事件对同一接收人只生成一条通知
        boolean exists = notificationRepository.exists(sourceEventId, recipientId);
        if (exists) {
            return;
        }
        Notification notification = Notification.create(
                recipientId,
                type,
                title,
                link,
                sourceEventId,
                Instant.now()
        );
        notificationRepository.save(notification);
    }
}