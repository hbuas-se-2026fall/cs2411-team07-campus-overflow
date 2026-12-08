package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.identity.api.event.UserRegisteredEvent;
import com.campusoverflow.qa.api.event.AnswerAcceptedEvent;
import com.campusoverflow.qa.api.event.AnswerEndorsedEvent;
import com.campusoverflow.qa.api.event.AnswerSubmittedEvent;
import com.campusoverflow.qa.api.event.VoteCastEvent;
import com.campusoverflow.reputation.api.event.BadgeAwardedEvent;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryBadges;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryBounties;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryLedger;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.MutableClock;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.RecordingAudit;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.RecordingEvents;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubIdentity;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubQa;
import com.campusoverflow.reputation.domain.BadgeAward;
import com.campusoverflow.reputation.domain.BadgeType;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.security.Role;
import java.math.BigInteger;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** T2-05/T2-06：声誉事件处理器接线——开户、采纳、投票、徽章，以及重复投递的幂等性。 */
class ReputationEventHandlersTest {

    private static final Instant NOW = Instant.parse("2026-10-08T02:00:00Z");
    private static final long ANSWER_AUTHOR = 9L;
    private static final long QUESTION_AUTHOR = 7L;

    private MutableClock clock;
    private InMemoryAccounts accounts;
    private InMemoryLedger ledger;
    private InMemoryBadges badges;
    private RecordingEvents events;
    private ReputationEventHandlers handlers;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(NOW);
        accounts = new InMemoryAccounts();
        ledger = new InMemoryLedger();
        badges = new InMemoryBadges();
        events = new RecordingEvents();
        InMemoryBounties bountyStore = new InMemoryBounties();
        BadgeService badgeService = new BadgeService(badges, events, clock);
        ReputationLedgerService ledgerService =
                new ReputationLedgerService(accounts, ledger, badgeService, events, clock);
        BountyService bountyService = new BountyService(bountyStore, accounts, ledgerService, new StubQa(),
                new StubIdentity(), events, new RecordingAudit(), clock);
        handlers = new ReputationEventHandlers(accounts, ledger, ledgerService, badgeService, bountyService, clock);
    }

    @Test
    @DisplayName("注册开户：教师 1000 积分、学生 0；重放不重复开户")
    void userRegisteredOpensAccountWithRoleBasedPoints() {
        handlers.on(new UserRegisteredEvent("evt-t", NOW, QUESTION_AUTHOR, "李老师", Role.TEACHER));
        handlers.on(new UserRegisteredEvent("evt-s", NOW, ANSWER_AUTHOR, "王小明", Role.STUDENT));

        assertThat(accounts.get(QUESTION_AUTHOR).availablePoints()).isEqualTo(1000);
        assertThat(accounts.get(ANSWER_AUTHOR).availablePoints()).isZero();
        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.ZERO);

        handlers.on(new UserRegisteredEvent("evt-s-again", NOW, ANSWER_AUTHOR, "王小明", Role.STUDENT));

        assertThat(accounts.findAll()).hasSize(2);
        assertThat(accounts.get(ANSWER_AUTHOR).availablePoints()).isZero();
    }

    @Test
    @DisplayName("采纳：回答者 +15、记流水、授“初露锋芒”，重复投递不重复记账")
    void answerAcceptedRecordsFifteenAndAwardsBadge() {
        accounts.save(ReputationAccount.open(ANSWER_AUTHOR, 0));

        handlers.on(accepted("evt-accept"));

        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.valueOf(15));
        assertThat(ledger.all()).hasSize(1);
        assertThat(ledger.all().get(0).reason()).isEqualTo(ReputationReason.ANSWER_ACCEPTED);
        assertThat(ledger.all().get(0).delta()).isEqualTo(15);
        assertThat(badges.findByUser(ANSWER_AUTHOR)).extracting(BadgeAward::type)
                .containsExactly(BadgeType.FIRST_ACCEPTED);
        assertThat(events.ofType(BadgeAwardedEvent.class)).hasSize(1);

        handlers.on(accepted("evt-accept"));

        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.valueOf(15));
        assertThat(ledger.all()).hasSize(1);
        assertThat(events.ofType(BadgeAwardedEvent.class)).hasSize(1);
    }

    @Test
    @DisplayName("自问自答被采纳时声誉不变、不记流水、不授采纳徽章")
    void selfAcceptedKeepsReputationUnchanged() {
        accounts.save(ReputationAccount.open(QUESTION_AUTHOR, 0));

        handlers.on(new AnswerAcceptedEvent("evt-self", NOW, 66L, 100L, QUESTION_AUTHOR, QUESTION_AUTHOR,
                QUESTION_AUTHOR, "自问自答"));

        assertThat(accounts.get(QUESTION_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.ZERO);
        assertThat(ledger.all()).isEmpty();
        assertThat(badges.findByUser(QUESTION_AUTHOR)).isEmpty();
    }

    @Test
    @DisplayName("投票：赞 +10、赞改踩 −12，重复投递只生效一次")
    void voteAppliesDeltaIdempotently() {
        accounts.save(ReputationAccount.open(ANSWER_AUTHOR, 0));

        handlers.on(vote("evt-v1", 0, 1));
        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.valueOf(10));

        handlers.on(vote("evt-v1", 0, 1));
        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.valueOf(10));

        handlers.on(vote("evt-v2", 1, -1));
        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.valueOf(-2));
        assertThat(ledger.all()).hasSize(2);
    }

    @Test
    @DisplayName("投票：单日正向收益累计到 200 后不再计入（195 + 10 只记 5）")
    void voteRespectsDailyCap() {
        accounts.save(ReputationAccount.open(ANSWER_AUTHOR, 0));
        ledger.append(LedgerEntry.of(ANSWER_AUTHOR, "seed", ReputationReason.ANSWER_VOTE, 195, "ANSWER", 66L, NOW));

        handlers.on(vote("evt-cap", 0, 1));

        assertThat(ledger.all()).hasSize(2);
        // 种子流水只用于模拟"今日已得 195"，账户本身未因此记账，所以这里只累计到账的 5
        assertThat(ledger.all().get(1).delta()).isEqualTo(5);
        assertThat(accounts.get(ANSWER_AUTHOR).reputation()).isEqualByComparingTo(BigInteger.valueOf(5));
    }

    @Test
    @DisplayName("回答提交授予“初来乍到”，多次提交只授一次")
    void answerSubmittedAwardsFirstAnswerBadgeOnce() {
        accounts.save(ReputationAccount.open(ANSWER_AUTHOR, 0));

        handlers.on(new AnswerSubmittedEvent("evt-a1", NOW, 66L, 100L, ANSWER_AUTHOR, QUESTION_AUTHOR, "红黑树"));
        handlers.on(new AnswerSubmittedEvent("evt-a2", NOW, 67L, 101L, ANSWER_AUTHOR, QUESTION_AUTHOR, "跳表"));

        assertThat(badges.findByUser(ANSWER_AUTHOR)).extracting(BadgeAward::type)
                .containsExactly(BadgeType.FIRST_ANSWER);
        assertThat(events.ofType(BadgeAwardedEvent.class)).hasSize(1);
    }

    @Test
    @DisplayName("教师认证授予“名师认可”")
    void answerEndorsedAwardsTeacherEndorsedBadge() {
        accounts.save(ReputationAccount.open(ANSWER_AUTHOR, 0));

        handlers.on(new AnswerEndorsedEvent("evt-e1", NOW, 66L, 100L, ANSWER_AUTHOR, 5L, "红黑树"));

        assertThat(badges.findByUser(ANSWER_AUTHOR)).extracting(BadgeAward::type)
                .containsExactly(BadgeType.TEACHER_ENDORSED);
    }

    private static AnswerAcceptedEvent accepted(String eventId) {
        return new AnswerAcceptedEvent(eventId, NOW, 66L, 100L, ANSWER_AUTHOR, QUESTION_AUTHOR, QUESTION_AUTHOR,
                "红黑树插入为什么失衡？");
    }

    private static VoteCastEvent vote(String eventId, int oldValue, int newValue) {
        return new VoteCastEvent(eventId, NOW, "ANSWER", 66L, ANSWER_AUTHOR, 11L, 100L, oldValue, newValue);
    }
}