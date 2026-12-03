package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.reputation.api.ReputationSummary;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryLedger;
import com.campusoverflow.reputation.domain.ReputationAccount;
import java.math.BigInteger;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** PB-27：Reputation 对外查询接口（单查与批量）。 */
class ReputationApiImplTest {

    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private ReputationApiImpl api;

    @BeforeEach
    void setUp() {
        accounts.with(ReputationAccount.reconstitute(3L, BigInteger.valueOf(120), 0, 0));
        accounts.with(ReputationAccount.reconstitute(4L, BigInteger.valueOf(40), 0, 0));
        ReconciliationService reconciliation = new ReconciliationService(accounts, new InMemoryLedger());
        api = new ReputationApiImpl(accounts, reconciliation);
    }

    @Test
    void summaryReturnsZeroForUnknownUser() {
        assertThat(api.summary(3)).isEqualTo(new ReputationSummary(3, 120));
        assertThat(api.summary(99)).isEqualTo(new ReputationSummary(99, 0));
    }

    @Test
    void batchReputationsDefaultsMissingUsersToZero() {
        Map<Long, Integer> values = api.reputations(List.of(3L, 4L, 99L));

        assertThat(values).containsEntry(3L, 120).containsEntry(4L, 40).containsEntry(99L, 0);
        assertThat(api.reputations(List.of())).isEmpty();
    }
}
