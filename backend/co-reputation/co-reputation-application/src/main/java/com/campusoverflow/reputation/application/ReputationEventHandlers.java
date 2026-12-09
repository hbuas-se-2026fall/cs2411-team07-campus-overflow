package com.campusoverflow.reputation.application;

import com.campusoverflow.identity.api.event.UserRegisteredEvent;
import com.campusoverflow.qa.api.event.AnswerAcceptedEvent;
import com.campusoverflow.qa.api.event.AnswerEndorsedEvent;
import com.campusoverflow.qa.api.event.AnswerSubmittedEvent;
import com.campusoverflow.qa.api.event.VoteCastEvent;
import com.campusoverflow.reputation.domain.BadgePolicy;
import com.campusoverflow.reputation.domain.BadgeType;
import com.campusoverflow.reputation.domain.LedgerRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.reputation.domain.ReputationRulebook;
import com.campusoverflow.shared.security.Role;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 订阅上游上下文的集成事件（由 OutboxRelay 在事务提交后投递，至少一次语义）。
 *
 * <p>每个处理器运行在自己的事务中，并通过"账本 (eventId,userId,reason) 唯一 + 徽章存在性检查"实现幂等；
 * 重复投递不会二次记账、也不会重复授徽章。</p>
 */
@Component
public class ReputationEventHandlers {

    private final ReputationAccountRepository accounts;
    private final LedgerRepository ledger;
    private final ReputationLedgerService ledgerService;
    private final BadgeService badges;
    private final BountyService bounties;
    private final Clock clock;

    public ReputationEventHandlers(ReputationAccountRepository accounts, LedgerRepository ledger,
                                   ReputationLedgerService ledgerService, BadgeService badges,
                                   BountyService bounties, Clock clock) {
        this.accounts = accounts;
        this.ledger = ledger;
        this.ledgerService = ledgerService;
        this.badges = badges;
        this.bounties = bounties;
        this.clock = clock;
    }

    /** 开户：教师（含管理员创建的教职工账号）1000 积分，学生 0；账户已存在则忽略，保证重放安全。 */
    @EventListener
    @Transactional
    public void on(UserRegisteredEvent e) {
        if (accounts.findByUserId(e.userId()).isPresent()) {
            return;
        }
        int initialPoints = ReputationRulebook.initialPoints(e.role() == Role.TEACHER);
        accounts.save(ReputationAccount.open(e.userId(), initialPoints));
    }

    /** 采纳：回答者 +15（自答+0）→ 按累计采纳数授徽章 → 结算该问题的悬赏。 */
    @EventListener
    @Transactional
    public void on(AnswerAcceptedEvent e) {
        long answerAuthorId = e.answerAuthorId();
        int delta = (int) ReputationRulebook.acceptedDelta(answerAuthorId, e.questionAuthorId());
        ledgerService.record(answerAuthorId, e.eventId(), ReputationReason.ANSWER_ACCEPTED, delta,
                "ANSWER", e.answerId());
        if (delta > 0) {
            long acceptedCount = ledger.countByUserAndReason(answerAuthorId, ReputationReason.ANSWER_ACCEPTED);
            BadgePolicy.forAcceptedCount(acceptedCount).forEach(type -> badges.grant(answerAuthorId, type));
        }
        // 自问自答被采纳时，这里会把悬赏退还给发起人（Bounty.settleOnAccept 负责）。
        bounties.settleOnAccept(e.questionId(), e.answerId(), answerAuthorId, e.eventId());
    }

    /** 投票：Delta 按 ±10/−2 规则计算，正向收益受"单日 200"上限约束。 */
    @EventListener
    @Transactional
    public void on(VoteCastEvent e) {
        int delta = ReputationRulebook.voteDelta(e.oldValue(), e.newValue());
        if (delta == 0) {
            return;
        }
        ReputationReason reason = "QUESTION".equals(e.targetType())
                ? ReputationReason.QUESTION_VOTE
                : ReputationReason.ANSWER_VOTE;
        int effective = delta > 0 ? applyDailyCap(e.targetAuthorId(), delta) : delta;
        ledgerService.record(e.targetAuthorId(), e.eventId(), reason, effective, e.targetType(), e.targetId());
    }

    /** 第一次提交回答即授予"初来乍到"（grant 内部幂等）。 */
    @EventListener
    @Transactional
    public void on(AnswerSubmittedEvent e) {
        badges.grant(e.answerAuthorId(), BadgeType.FIRST_ANSWER);
    }

    /** 回答被教师认证即授予"名师认可"（grant 内部幂等）。 */
    @EventListener
    @Transactional
    public void on(AnswerEndorsedEvent e) {
        badges.grant(e.answerAuthorId(), BadgeType.TEACHER_ENDORSED);
    }

    /** 同日正向投票所得超过 200 的部分不计：上限按 UTC 自然日统计。 */
    private int applyDailyCap(long authorId, int delta) {
        Instant todayStart = clock.instant()
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant();
        BigInteger gained = BigInteger.valueOf(ledger.sumPositiveVoteDeltaSince(authorId, todayStart));
        return ReputationRulebook.applyDailyCap(BigInteger.valueOf(delta), gained).intValue();
    }
}