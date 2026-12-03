package com.campusoverflow.reputation.application;

import com.campusoverflow.identity.api.IdentityApi;
import com.campusoverflow.identity.api.UserSummary;
import com.campusoverflow.qa.api.QaQueryApi;
import com.campusoverflow.qa.api.QuestionRef;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import com.campusoverflow.reputation.api.event.BountyClosedEvent;
import com.campusoverflow.reputation.api.event.BountyOpenedEvent;
import com.campusoverflow.reputation.domain.Bounty;
import com.campusoverflow.reputation.domain.BountyRepository;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationAccountRepository;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.audit.AuditTrail;
import com.campusoverflow.shared.domain.ConflictException;
import com.campusoverflow.shared.domain.NotFoundException;
import com.campusoverflow.shared.event.EventIds;
import com.campusoverflow.shared.event.IntegrationEventPublisher;
import com.campusoverflow.shared.security.Actor;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 用例：悬赏的发起、结算、到期退款。积分冻结与悬赏状态在同一事务中变更。 */
@Service
public class BountyService {

    /** 单次定时任务最多处理的到期悬赏数量，避免长事务。 */
    private static final int EXPIRE_BATCH = 100;

    private final BountyRepository bounties;
    private final ReputationAccountRepository accounts;
    private final ReputationLedgerService ledgerService;
    private final QaQueryApi qa;
    private final IdentityApi identity;
    private final IntegrationEventPublisher events;
    private final AuditTrail audit;
    private final Clock clock;

    public BountyService(BountyRepository bounties, ReputationAccountRepository accounts,
                         ReputationLedgerService ledgerService, QaQueryApi qa, IdentityApi identity,
                         IntegrationEventPublisher events, AuditTrail audit, Clock clock) {
        this.bounties = bounties;
        this.accounts = accounts;
        this.ledgerService = ledgerService;
        this.qa = qa;
        this.identity = identity;
        this.events = events;
        this.audit = audit;
        this.clock = clock;
    }

    /**
     * 发起悬赏：查问题 → 校验管理者与问题状态 → 拒绝重复悬赏 → 冻结发起人积分 → 保存并发布 BountyOpened。
     */
    @Transactional
    public long open(Actor actor, long questionId, int points, int days) {
        QuestionRef question = qa.findQuestion(questionId)
                .orElseThrow(() -> new NotFoundException("REP-4002", "问题不存在或已删除"));
        boolean questionOpen = !question.deleted() && question.acceptedAnswerId() == null;
        boolean sponsorManagesCourse = identity.canManageCourse(actor.userId(), question.courseId());
        if (bounties.findOpenByQuestion(questionId).isPresent()) {
            throw new ConflictException("REP-2001", "该问题已有进行中的悬赏");
        }
        Instant now = clock.instant();
        Bounty bounty = Bounty.open(questionId, questionOpen, actor, sponsorManagesCourse, points, days, now);
        ReputationAccount sponsor = accounts.findByUserId(actor.userId())
                .orElseThrow(() -> new NotFoundException("REP-4001", "声誉账户不存在"));
        sponsor.freezePoints(points);
        Bounty saved = bounties.save(bounty);
        accounts.save(sponsor);
        events.publish(new BountyOpenedEvent(EventIds.next(), now, saved.id(), questionId, actor.userId(), points,
                saved.expiresAt()));
        audit.record("BOUNTY_OPEN", actor.userId(), "BOUNTY", String.valueOf(saved.id()),
                "questionId=" + questionId + ", points=" + points + ", days=" + days);
        return saved.id();
    }

    /** 由 AnswerAccepted 事件触发（在处理器事务内）。幂等：悬赏已结束则直接返回。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void settleOnAccept(long questionId, long answerId, long winnerId, String sourceEventId) {
        Optional<Bounty> open = bounties.findOpenByQuestion(questionId);
        if (open.isEmpty()) {
            // 从未发起、已结算或已到期：重复投递事件时直接跳过（幂等）
            return;
        }
        Bounty bounty = open.get();
        ReputationAccount sponsor = accounts.findByUserId(bounty.sponsorId())
                .orElseThrow(() -> new NotFoundException("REP-4001", "声誉账户不存在"));
        Instant now = clock.instant();
        if (winnerId == bounty.sponsorId()) {
            // 自问自答被采纳：不发放悬赏，关闭并退回冻结积分
            closeAndRefund(bounty, sponsor, now);
            return;
        }
        bounty.award(answerId, winnerId, now);
        sponsor.spendFrozen(bounty.points());
        bounties.save(bounty);
        accounts.save(sponsor);
        ledgerService.record(winnerId, sourceEventId, ReputationReason.BOUNTY_AWARDED, bounty.points(), "BOUNTY",
                bounty.id());
        events.publish(new BountyAwardedEvent(EventIds.next(), now, bounty.id(), questionId, bounty.sponsorId(),
                winnerId, bounty.points()));
        audit.record("BOUNTY_AWARDED", winnerId, "BOUNTY", String.valueOf(bounty.id()),
                "questionId=" + questionId + ", answerId=" + answerId + ", points=" + bounty.points());
    }

    /** 到期未采纳的悬赏：关闭并退回冻结积分。由定时任务调用。 */
    @Transactional
    public int expireDue() {
        Instant now = clock.instant();
        List<Bounty> due = bounties.findDue(now, EXPIRE_BATCH);
        int closed = 0;
        for (Bounty bounty : due) {
            Optional<ReputationAccount> sponsor = accounts.findByUserId(bounty.sponsorId());
            if (sponsor.isEmpty()) {
                continue;
            }
            closeAndRefund(bounty, sponsor.get(), now);
            closed++;
        }
        return closed;
    }

    @Transactional(readOnly = true)
    public Optional<BountyView> latest(long questionId) {
        return bounties.findLatestByQuestion(questionId).map(bounty -> new BountyView(
                bounty.id(), bounty.questionId(), bounty.sponsorId(),
                identity.findUser(bounty.sponsorId()).map(UserSummary::displayName)
                        .orElse("用户" + bounty.sponsorId()),
                bounty.points(), bounty.status().name(), bounty.createdAt(), bounty.expiresAt(),
                bounty.winnerId(), bounty.answerId()));
    }

    /** 关闭悬赏并把冻结积分退回发起人可用余额。 */
    private void closeAndRefund(Bounty bounty, ReputationAccount sponsor, Instant now) {
        bounty.close(now);
        sponsor.refundFrozen(bounty.points());
        bounties.save(bounty);
        accounts.save(sponsor);
        events.publish(new BountyClosedEvent(EventIds.next(), now, bounty.id(), bounty.questionId(),
                bounty.sponsorId(), bounty.points()));
        audit.record("BOUNTY_CLOSED", bounty.sponsorId(), "BOUNTY", String.valueOf(bounty.id()),
                "refunded=" + bounty.points());
    }
}
