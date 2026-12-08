package com.campusoverflow.discovery.application;

import com.campusoverflow.discovery.domain.notification.MentionParser;
import com.campusoverflow.discovery.domain.notification.Notification;
import com.campusoverflow.discovery.domain.notification.NotificationType;
import com.campusoverflow.discovery.domain.notification.NotificationRepository;
import com.campusoverflow.qa.api.event.AnswerAcceptedEvent;
import com.campusoverflow.qa.api.event.AnswerEndorsedEvent;
import com.campusoverflow.qa.api.event.AnswerSubmittedEvent;
import com.campusoverflow.qa.api.event.CommentPostedEvent;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

/**
 * 通知中心：把上游事件转换为站内通知。
 * 【Walking Skeleton】Sprint1 空实现，Sprint3 替换真实业务逻辑
 */
@Component
public class NotificationProjector {

    private final NotificationRepository notificationRepository;

    public NotificationProjector(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @EventListener
    @Transactional
    public void on(AnswerSubmittedEvent e) {
        if (e.questionAuthorId() != e.answerAuthorId()) {
            String title = String.format("你的问题「%s」收到了新回答", e.questionTitle());
            notify(e.questionAuthorId(), NotificationType.ANSWER_RECEIVED, title, "", e.eventId());
        }
    }

    @EventListener
    @Transactional
    public void on(AnswerAcceptedEvent e) {
        if (e.answerAuthorId() != e.acceptedById()) {
            String title = String.format("你的回答被采纳（问题：%s）", e.questionTitle());
            notify(e.answerAuthorId(), NotificationType.ANSWER_ACCEPTED, title, "", e.eventId());
        }
    }

    @EventListener
    @Transactional
    public void on(AnswerEndorsedEvent e) {
        String title = String.format("你的回答获得教师认证（问题：%s）", e.questionTitle());
        notify(e.answerAuthorId(), NotificationType.ANSWER_ENDORSED, title, "", e.eventId());
    }

    @EventListener
    @Transactional
    public void on(CommentPostedEvent e) {
        Set<String> mentions = MentionParser.extract(e.body());
        for (String nickname : mentions) {
            // TODO 待 UserDirectory 完成后实现：
            // 1. 通过 nickname 查询 userId
            // 2. 判断不是自己@自己
            // 3. 调用 notify 发送 MENTIONED 类型通知
        }
    }

    @EventListener
    @Transactional
    public void on(BountyAwardedEvent e) {
        String title = String.format("你获得悬赏奖励，分值：%d", e.points());
        notify(e.winnerId(), NotificationType.BOUNTY_AWARDED, title, "", e.eventId());
    }

    private void notify(long recipientId,
                        NotificationType type,
                        String title,
                        String link,
                        String sourceEventId) {
        // 改成调用仓库里已有的短名称 exists 方法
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
