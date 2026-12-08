package com.campusoverflow.reputation.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.campusoverflow.reputation.api.event.ReputationChangedEvent;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryAccounts;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryLeaderboard;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.InMemoryProcessed;
import com.campusoverflow.reputation.application.fake.ReputationTestFixtures.StubIdentity;
import com.campusoverflow.reputation.domain.ReputationAccount;
import com.campusoverflow.shared.security.Role;
import java.math.BigInteger;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** PB-26：排行榜幂等更新与周/月/学期/总榜取数。 */
class LeaderboardServiceTest {

    private static final Instant NOW = Instant.parse("2026-10-08T02:00:00Z");

    private final InMemoryLeaderboard store = new InMemoryLeaderboard();
    private final InMemoryAccounts accounts = new InMemoryAccounts();
    private final StubIdentity identity = new StubIdentity();
    private final InMemoryProcessed processed = new InMemoryProcessed();

    private LeaderboardService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(NOW, Clock.systemUTC().getZone());
        service = new LeaderboardService(store, accounts, identity, processed, clock);
        identity.withUser(3, "陈雨洁", Role.STUDENT, false)
                .withUser(4, "赵清媛", Role.TEACHER, true);
        accounts.with(ReputationAccount.reconstitute(3L, BigInteger.valueOf(120), 0, 0));
        accounts.with(ReputationAccount.reconstitute(4L, BigInteger.valueOf(200), 0, 0));
    }

    @Test
    void duplicateReputationEventUpdatesScoreOnce() {
        ReputationChangedEvent event = new ReputationChangedEvent("evt-1", NOW, 3, 10, 10, "ANSWER_VOTE");

        service.on(event);
        service.on(event);

        assertThat(store.scores()).containsEntry(3L, 10L);
        assertThat(store.incrementCount()).isEqualTo(1);
    }

    @Test
    void topOfWeekRanksAndResolvesDisplayName() {
        store.increment(3, 10, NOW);
        store.increment(4, 5, NOW);

        List<LeaderboardEntryView> rows = service.top(LeaderboardPeriod.WEEK, 2);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).rank()).isEqualTo(1);
        assertThat(rows.get(0).userId()).isEqualTo(3);
        assertThat(rows.get(0).score()).isEqualTo(10);
        assertThat(rows.get(0).displayName()).isEqualTo("陈雨洁");
        assertThat(rows.get(0).verified()).isFalse();
        assertThat(rows.get(1).rank()).isEqualTo(2);
    }

    @Test
    void allTimeBoardReadsAccounts() {
        List<LeaderboardEntryView> rows = service.top(LeaderboardPeriod.ALL, 2);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).userId()).isEqualTo(4);
        assertThat(rows.get(0).score()).isEqualTo(200);
        assertThat(rows.get(0).displayName()).isEqualTo("赵清媛");
        assertThat(rows.get(0).verified()).isTrue();
    }
}
