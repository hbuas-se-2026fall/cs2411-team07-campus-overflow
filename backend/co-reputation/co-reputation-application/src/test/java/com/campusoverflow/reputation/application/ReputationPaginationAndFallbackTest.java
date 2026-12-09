package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryBadges;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryLedger;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubIdentity;
import com.campusoverflow.reputation.domain.LedgerEntry;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.reputation.domain.ReputationReason;
import com.campusoverflow.shared.page.PageRequest;
import com.campusoverflow.shared.page.PageResult;
import com.campusoverflow.shared.security.Actor;
import com.campusoverflow.shared.security.Role;
import java.math.BigInteger;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 声誉查询的分页与回退补充测试。
 *
 * <p>现有 ReputationQueryServiceTest 覆盖了可见性与越权主流程；本类补齐
 * 流水翻页、最新在前排序、未知用户的显示名回退与空流水返回，
 * 用于验证 PageRequest 边界契约不会在翻页时丢数据。</p>
 */
class ReputationPaginationAndFallbackTest {

    private static final Instant NOW = Instant.parse("2026-10-08T02:00:00Z");
    private static final Actor OWNER = new Actor(3, "陈雨洁", Role.STUDENT);

    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private final InMemoryLedger ledger = new InMemoryLedger();
    private final InMemoryBadges badges = new InMemoryBadges();
    private final StubIdentity identity = new StubIdentity();

    private ReputationQueryService service;

    @BeforeEach
    void setUp() {
        accounts.with(ReputationAccount.reconstitute(3L, BigInteger.valueOf(65), 950, 50));
        identity.withUser(3, "陈雨洁", Role.STUDENT, true);
        for (int i = 1; i <= 25; i++) {
            ledger.append(LedgerEntry.of(3, "evt-" + i, ReputationReason.ANSWER_ACCEPTED, 15,
                    "ANSWER", i, NOW.plusSeconds(i)));
        }
        service = new ReputationQueryService(accounts, ledger, badges, identity);
    }

    @Test
    void ledgerReturnsRequestedPageNewestFirst() {
        PageResult<LedgerEntryView> firstPage = service.ledger(3, OWNER, new PageRequest(1, 10));
        assertThat(firstPage.total()).isEqualTo(25);
        assertThat(firstPage.items()).hasSize(10);
        assertThat(firstPage.items().get(0).createdAt()).isEqualTo(NOW.plusSeconds(25));

        PageResult<LedgerEntryView> secondPage = service.ledger(3, OWNER, new PageRequest(2, 10));
        assertThat(secondPage.total()).isEqualTo(25);
        assertThat(secondPage.items()).hasSize(10);
        assertThat(secondPage.items().get(0).createdAt()).isEqualTo(NOW.plusSeconds(15));

        PageResult<LedgerEntryView> thirdPage = service.ledger(3, OWNER, new PageRequest(3, 10));
        assertThat(thirdPage.items()).hasSize(5);
    }

    @Test
    void ledgerPageBeyondLastReturnsEmptyButKeepsTotal() {
        PageResult<LedgerEntryView> beyond = service.ledger(3, OWNER, new PageRequest(9, 10));
        assertThat(beyond.total()).isEqualTo(25);
        assertThat(beyond.items()).isEmpty();
    }

    @Test
    void profileOfUnknownUserFallsBackToGeneratedName() {
        ReputationProfileView view = service.profile(99, new Actor(99, "未知用户", Role.STUDENT));
        assertThat(view.displayName()).isEqualTo("用户99");
        assertThat(view.reputation()).isZero();
        assertThat(view.availablePoints()).isZero();
        assertThat(view.frozenPoints()).isZero();
        assertThat(view.badges()).isEmpty();
    }

    @Test
    void ledgerForUserWithoutEntriesReturnsEmptyPage() {
        PageResult<LedgerEntryView> empty = service.ledger(7, new Actor(7, "新同学", Role.STUDENT),
                new PageRequest(1, 20));
        assertThat(empty.total()).isZero();
        assertThat(empty.items()).isEmpty();
    }
}
