package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryBadges;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryLedger;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubIdentity;
import com.campusoverflow.reputation.domain.BadgeAward;
import com.campusoverflow.reputation.domain.BadgeType;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.domain.ForbiddenException;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.math.BigInteger;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** PB-27：声誉档案（积分可见性）与声誉流水（仅本人/管理员）。 */
class ReputationQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T02:00:00Z");

    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private final InMemoryLedger ledger = new InMemoryLedger();
    private final InMemoryBadges badges = new InMemoryBadges();
    private final StubIdentity identity = new StubIdentity();

    private ReputationQueryService service;

    @BeforeEach
    void setUp() {
        accounts.with(ReputationAccount.reconstitute(3L, BigInteger.valueOf(65), 950, 50));
        identity.withUser(3, "陈雨洁", Role.STUDENT, true)
                .withUser(1, "路人甲", Role.STUDENT, false)
                .withUser(8, "管理员", Role.ADMIN, true);
        badges.award(new BadgeAward(3, BadgeType.FIRST_ACCEPTED, NOW));
        ledger.append(LedgerEntry.of(3, "evt-accept-1", ReputationReason.ANSWER_ACCEPTED, 15, "ANSWER", 55, NOW));
        service = new ReputationQueryService(accounts, ledger, badges, identity);
    }

    @Test
    void profileHidesPointsFromOtherUsers() {
        ReputationProfileView asOther = service.profile(3, new Actor(1, "路人甲", Role.STUDENT));
        assertThat(asOther.reputation()).isEqualTo(65);
        assertThat(asOther.displayName()).isEqualTo("陈雨洁");
        assertThat(asOther.availablePoints()).isNull();
        assertThat(asOther.frozenPoints()).isNull();
        assertThat(asOther.badges()).hasSize(1);
        assertThat(asOther.badges().get(0).code()).isEqualTo("FIRST_ACCEPTED");
        assertThat(asOther.badges().get(0).name()).isEqualTo("初露锋芒");
    }

    @Test
    void profileShowsPointsToSelfAndAdmin() {
        ReputationProfileView asSelf = service.profile(3, new Actor(3, "陈雨洁", Role.STUDENT));
        assertThat(asSelf.availablePoints()).isEqualTo(950);
        assertThat(asSelf.frozenPoints()).isEqualTo(50);

        ReputationProfileView asAdmin = service.profile(3, new Actor(8, "管理员", Role.ADMIN));
        assertThat(asAdmin.availablePoints()).isEqualTo(950);
    }

    @Test
    void ledgerIsVisibleOnlyToOwnerOrAdmin() {
        assertThatThrownBy(() -> service.ledger(3, new Actor(1, "路人甲", Role.STUDENT), new PageRequest(1, 20)))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("只能查看自己的声誉流水");
        assertThatThrownBy(() -> service.ledger(3, null, new PageRequest(1, 20)))
                .isInstanceOf(ForbiddenException.class);

        PageResult<LedgerEntryView> own = service.ledger(3, new Actor(3, "陈雨洁", Role.STUDENT),
                new PageRequest(1, 20));
        assertThat(own.total()).isEqualTo(1);
        assertThat(own.items()).hasSize(1);
        assertThat(own.items().get(0).delta()).isEqualTo(15);
        assertThat(own.items().get(0).reason()).isEqualTo("ANSWER_ACCEPTED");
        assertThat(own.items().get(0).reasonLabel()).isEqualTo("回答被采纳");

        PageResult<LedgerEntryView> byAdmin = service.ledger(3, new Actor(8, "管理员", Role.ADMIN),
                new PageRequest(1, 20));
        assertThat(byAdmin.total()).isEqualTo(1);
    }

    @Test
    void profileWithoutAccountFallsBackToZeroReputation() {
        ReputationProfileView view = service.profile(99, new Actor(3, "陈雨洁", Role.STUDENT));
        assertThat(view.reputation()).isZero();
        assertThat(view.badges()).isEmpty();
    }
}
