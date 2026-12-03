package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.qa.api.QuestionRef;
import com.campusoverflow.reputation.api.event.BountyAwardedEvent;
import com.campusoverflow.reputation.api.event.BountyClosedEvent;
import com.campusoverflow.reputation.api.event.BountyOpenedEvent;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryBadges;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryBounties;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryLedger;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.MutableClock;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.RecordingAudit;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.RecordingEvents;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubIdentity;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubQa;
import com.campusoverflow.reputation.domain.BountyStatus;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.domain.ConflictException;
import com.campusoverflow.shared.domain.ForbiddenException;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.math.BigInteger;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** PB-24 / PB-25：悬赏发起、冻结、结算、自答退款、到期退款与幂等。 */
class BountyServiceTest {

    private final MutableClock clock = new MutableClock(ReputationTestFixtures.NOW);
    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private final InMemoryLedger ledger = new InMemoryLedger();
    private final InMemoryBounties bounties = new InMemoryBounties();
    private final InMemoryBadges badges = new InMemoryBadges();
    private final RecordingEvents events = new RecordingEvents();
    private final RecordingAudit audit = new RecordingAudit();
    private final StubIdentity identity = new StubIdentity();
    private final StubQa qa = new StubQa();
    private final Actor teacher = new Actor(9, "王老师", Role.TEACHER);
    private final Actor student = new Actor(3, "陈雨洁", Role.STUDENT);

    private BountyService service;

    @BeforeEach
    void setUp() {
        accounts.with(ReputationAccount.reconstitute(9L, BigInteger.ZERO, 1000, 0));
        accounts.with(ReputationAccount.reconstitute(3L, BigInteger.ZERO, 0, 0));
        identity.withUser(9, "王老师", Role.TEACHER, true)
                .withCourseManager(9)
                .withUser(3, "陈雨洁", Role.STUDENT, false);
        qa.withQuestion(new QuestionRef(10, 1L, 100L, "跳表的原理是什么", null, false));
        BadgeService badgeService = new BadgeService(badges, events, clock);
        ReputationLedgerService ledgerService = new ReputationLedgerService(accounts, ledger, badgeService, events,
                clock);
        service = new BountyService(bounties, accounts, ledgerService, qa, identity, events, audit, clock);
    }

    @Test
    void opensBountyFreezesPointsThenSettlesWinner() {
        long id = service.open(teacher, 10, 50, 7);

        assertThat(id).isPositive();
        assertThat(accounts.get(9).availablePoints()).isEqualTo(950);
        assertThat(accounts.get(9).frozenPoints()).isEqualTo(50);
        assertThat(events.ofType(BountyOpenedEvent.class)).hasSize(1);
        assertThat(bounties.all()).hasSize(1);

        BountyView view = service.latest(10).orElseThrow();
        assertThat(view.status()).isEqualTo("OPEN");
        assertThat(view.sponsorName()).isEqualTo("王老师");
        assertThat(view.points()).isEqualTo(50);

        service.settleOnAccept(10, 55, 3, "evt-accept-1");

        assertThat(accounts.get(9).frozenPoints()).isZero();
        assertThat(accounts.get(9).availablePoints()).isEqualTo(950);
        assertThat(accounts.get(3).reputation().intValue()).isEqualTo(50);
        assertThat(ledger.all()).hasSize(1);
        assertThat(ledger.all().get(0).reason()).isEqualTo(ReputationReason.BOUNTY_AWARDED);
        assertThat(ledger.all().get(0).eventId()).isEqualTo("evt-accept-1");
        assertThat(bounties.all().get(0).status()).isEqualTo(BountyStatus.AWARDED);
        assertThat(events.ofType(BountyAwardedEvent.class)).hasSize(1);
        assertThat(audit.all()).anyMatch(record -> record.startsWith("BOUNTY_AWARDED"));
    }

    @Test
    void repeatedAcceptEventDoesNotSettleTwice() {
        service.open(teacher, 10, 50, 7);
        service.settleOnAccept(10, 55, 3, "evt-accept-1");
        service.settleOnAccept(10, 55, 3, "evt-accept-1");

        assertThat(ledger.all()).hasSize(1);
        assertThat(accounts.get(3).reputation().intValue()).isEqualTo(50);
        assertThat(accounts.get(9).frozenPoints()).isZero();
        assertThat(events.ofType(BountyAwardedEvent.class)).hasSize(1);
    }

    @Test
    void sponsorAcceptingOwnAnswerClosesAndRefunds() {
        service.open(teacher, 10, 50, 7);

        service.settleOnAccept(10, 99, 9, "evt-self");

        assertThat(accounts.get(9).availablePoints()).isEqualTo(1000);
        assertThat(accounts.get(9).frozenPoints()).isZero();
        assertThat(ledger.all()).isEmpty();
        assertThat(bounties.all().get(0).status()).isEqualTo(BountyStatus.EXPIRED);
        assertThat(events.ofType(BountyAwardedEvent.class)).isEmpty();
        assertThat(events.ofType(BountyClosedEvent.class)).hasSize(1);
        assertThat(events.ofType(BountyClosedEvent.class).get(0).refundedPoints()).isEqualTo(50);
    }

    @Test
    void dueBountyExpiresAndRefunds() {
        service.open(teacher, 10, 50, 1);

        assertThat(service.expireDue()).isZero();

        clock.advance(Duration.ofDays(1));

        assertThat(service.expireDue()).isEqualTo(1);
        assertThat(accounts.get(9).availablePoints()).isEqualTo(1000);
        assertThat(accounts.get(9).frozenPoints()).isZero();
        assertThat(bounties.all().get(0).status()).isEqualTo(BountyStatus.EXPIRED);
        assertThat(events.ofType(BountyClosedEvent.class).get(0).refundedPoints()).isEqualTo(50);
        // 幂等：已关闭的悬赏不会被重复退款
        assertThat(service.expireDue()).isZero();
        assertThat(accounts.get(9).availablePoints()).isEqualTo(1000);
    }

    @Test
    void openIsRejectedForNonManagerAndDuplicateAndInsufficientPoints() {
        assertThatThrownBy(() -> service.open(student, 10, 50, 7))
                .isInstanceOf(ForbiddenException.class);

        accounts.with(ReputationAccount.reconstitute(9L, BigInteger.ZERO, 40, 0));
        assertThatThrownBy(() -> service.open(teacher, 10, 50, 7))
                .isInstanceOf(com.campusoverflow.shared.domain.BusinessRuleException.class);

        accounts.with(ReputationAccount.reconstitute(9L, BigInteger.ZERO, 1000, 0));
        service.open(teacher, 10, 50, 7);
        assertThatThrownBy(() -> service.open(teacher, 10, 50, 7))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void latestIsEmptyWhenQuestionHasNoBounty() {
        assertThat(service.latest(10)).isEmpty();
    }
}
